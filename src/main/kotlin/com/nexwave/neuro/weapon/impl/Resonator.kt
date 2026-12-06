package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Bukkit
import org.bukkit.FluidCollisionMode
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerAnimationEvent
import org.bukkit.event.player.PlayerAnimationType
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Содержит логику, связанную с модулем оружия.
 */
class Resonator(override val id: String) : WeaponHandler() {

    private val activeAbility = mutableMapOf<UUID, Long>()
    private val lockedTarget = mutableMapOf<UUID, UUID>()

    private val KNOCKBACK_RESISTANCE_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000012")

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onTick(player: Player, item: ItemStack) {
        val slowDuration = getInt("base-slow-duration", 100)
        val slowAmplifier = getInt("base-slow-amplifier", 0)
        player.addPotionEffect(PotionEffect(PotionEffectType.SLOW, slowDuration, slowAmplifier, false, false))

        val fatigueDuration = getInt("base-fatigue-duration", 100)
        val fatigueAmplifier = getInt("base-fatigue-amplifier", 0)
        player.addPotionEffect(PotionEffect(PotionEffectType.SLOW_DIGGING, fatigueDuration, fatigueAmplifier, false, false))

        val uuid = player.uniqueId
        val isActive = activeAbility.getOrDefault(uuid, 0) > System.currentTimeMillis()

        val kbAttr = player.getAttribute(Attribute.GENERIC_KNOCKBACK_RESISTANCE) ?: return

        if (isActive) {
            player.addPotionEffect(PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, 20, 0, false, false))
            if (kbAttr.modifiers.none { it.uniqueId == KNOCKBACK_RESISTANCE_MODIFIER_UUID }) {
                kbAttr.addModifier(AttributeModifier(KNOCKBACK_RESISTANCE_MODIFIER_UUID, "ResonatorKB", 1.0, AttributeModifier.Operation.ADD_NUMBER))
            }
        } else {
            kbAttr.modifiers.find { it.uniqueId == KNOCKBACK_RESISTANCE_MODIFIER_UUID }?.let { kbAttr.removeModifier(it) }
            lockedTarget.remove(uuid)
            activeAbility.remove(uuid)
        }
    }

    /**
     * Обрабатывает событие `PlayerInteractEntityEvent` и запускает профильную реакцию модуля.
     */
    override fun onInteractEntity(player: Player, item: ItemStack, event: PlayerInteractEntityEvent) {
        val target = event.rightClicked as? LivingEntity ?: return
        val uuid = player.uniqueId
        val cooldownKey = getAbilityCooldownKey()

        if (activeAbility.getOrDefault(uuid, 0) <= System.currentTimeMillis()) {
            if (!CooldownManager.checkAndSet(player, id, cooldownKey)) return
            val durationMs = (getDouble("long-attack-duration", 15.0) * 1000.0).toLong()
            activeAbility[uuid] = System.currentTimeMillis() + durationMs

            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.resonator.long_attack"))
            player.playSound(player.location, Sound.BLOCK_ANVIL_LAND, 1f, 0.5f)
            Bukkit.getPluginManager().callEvent(NeuroAbilityUseEvent(player, id, item, "interact_entity", target))
        }

        lockedTarget[uuid] = target.uniqueId
    }

    private val processingSwing = mutableSetOf<UUID>()

    /**
     * Обрабатывает событие `PlayerAnimationEvent` и запускает профильную реакцию модуля.
     */
    override fun onPlayerAnimation(player: Player, event: PlayerAnimationEvent) {
        if (event.animationType != PlayerAnimationType.ARM_SWING) return

        val uuid = player.uniqueId

        if (!processingSwing.add(uuid)) return

        try {
            if (activeAbility.getOrDefault(uuid, 0) <= System.currentTimeMillis()) return

            if (getBoolean("require-crit", true)) {
                val threshold = getDouble("crit-cooldown-threshold", 0.9)
                if (player.attackCooldown < threshold) return
            }

            val mineCheck = player.world.rayTrace(
                player.eyeLocation,
                player.eyeLocation.direction,
                4.5,
                FluidCollisionMode.NEVER,
                true,
                1.0
            ) { it is LivingEntity && it != player }
            if (mineCheck != null && mineCheck.hitEntity == null) return

            var target = getLockedTarget(player)

            if (target != null) {
                val maxDistance = getDouble("long-attack-reach", getVanillaReach())
                if (!isFacingTarget(player, target) || player.eyeLocation.distance(target.eyeLocation) > maxDistance) {
                    return
                }
            } else {
                target = findTargetInArea(player) ?: return
                lockedTarget[uuid] = target.uniqueId
            }

            val realDamage = calculateRealDamage(player, player.inventory.itemInMainHand, target)

            drawResonatorBeam(player, target)
            target.damage(realDamage, player)
            player.swingMainHand()
            spawnHitAnimation(target)
        } finally {
            processingSwing.remove(uuid)
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getLockedTarget(player: Player): LivingEntity? {
        val id = lockedTarget[player.uniqueId] ?: return null
        val entity = player.world.getEntity(id) as? LivingEntity ?: return null
        if (!entity.isValid || entity.isDead) {
            lockedTarget.remove(player.uniqueId)
            return null
        }
        return entity
    }

    /**
     * Ищет подходящий объект по доступному контексту.
     */
    private fun findTargetInArea(player: Player): LivingEntity? {
        val reach = getDouble("long-attack-reach", getVanillaReach())

        val rayHit = player.world.rayTrace(
            player.eyeLocation,
            player.eyeLocation.direction,
            reach,
            FluidCollisionMode.NEVER,
            true,
            1.0,
            { it is LivingEntity && it != player }
        )?.hitEntity as? LivingEntity
        if (rayHit != null) return rayHit

        return player.world.getNearbyEntities(player.eyeLocation, reach, reach, reach)
            .asSequence()
            .filterIsInstance<LivingEntity>()
            .filter { it != player && it.isValid && !it.isDead }
            .filter { player.eyeLocation.distance(it.eyeLocation) <= reach }
            .filter { isFacingTarget(player, it) }
            .minByOrNull { player.eyeLocation.distance(it.eyeLocation) }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isFacingTarget(player: Player, target: LivingEntity): Boolean {
        val playerDir = player.eyeLocation.direction.normalize()
        val toTarget = target.eyeLocation.toVector().subtract(player.eyeLocation.toVector()).normalize()
        return playerDir.dot(toTarget) >= cos(Math.toRadians(getMaxLookAngle()))
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun drawResonatorBeam(player: Player, target: LivingEntity) {
        val start = player.eyeLocation
        val end = target.eyeLocation.clone().add(0.0, 0.35, 0.0)
        val dir = end.toVector().subtract(start.toVector()).normalize()
        val length = start.distance(end)

        val stepsPerBlock = getDouble("beam-steps-per-block", 5.5)
        val steps = (length * stepsPerBlock).toInt().coerceIn(6, 30)

        val mainParticle    = getParticle("beam-particle",        Particle.CRIT_MAGIC)
        val accentParticle  = getParticle("beam-accent-particle", Particle.END_ROD)
        val accentInterval  = getInt("beam-accent-interval", 5)
        val hitParticle     = getParticle("beam-hit-particle",    Particle.CRIT)
        val hitCount        = getInt("beam-hit-count", 7)

        for (i in 0..steps) {
            val pos = start.clone().add(dir.clone().multiply(i.toDouble() / steps * length))
            player.world.spawnParticle(mainParticle, pos, 1, 0.0, 0.0, 0.0, 0.0)
            if (accentInterval > 0 && i % accentInterval == 0) {
                player.world.spawnParticle(accentParticle, pos, 1, 0.03, 0.03, 0.03, 0.01)
            }
        }

        player.world.spawnParticle(hitParticle, end, hitCount, 0.15, 0.15, 0.15, 0.12)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getParticle(key: String, default: Particle): Particle {
        val name = getSettings()?.get(key) as? String ?: return default
        if (name.isBlank()) return default
        return try { Particle.valueOf(name.uppercase().trim()) } catch (_: IllegalArgumentException) { default }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun calculateRealDamage(player: Player, item: ItemStack, target: LivingEntity): Double {
        var damage = player.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)?.value ?: 1.0

        val cooldown = player.attackCooldown.toDouble()
        damage *= 0.2 + cooldown * cooldown * 0.8

        player.getPotionEffect(PotionEffectType.INCREASE_DAMAGE)?.let {
            damage += (it.amplifier + 1) * 3.0
        }

        player.getPotionEffect(PotionEffectType.WEAKNESS)?.let {
            damage -= (it.amplifier + 1) * 0.5
        }

        damage += getVanillaEnchantBonus(item, target)

        return damage.coerceAtLeast(0.5)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getVanillaEnchantBonus(item: ItemStack, target: LivingEntity): Double {
        var bonus = 0.0

        val sharpness = item.getEnchantmentLevel(Enchantment.DAMAGE_ALL)
        if (sharpness > 0) {
            bonus += 0.5 * sharpness + 0.5
        }

        val smite = item.getEnchantmentLevel(Enchantment.DAMAGE_UNDEAD)
        if (smite > 0 && isUndead(target)) {
            bonus += 2.5 * smite
        }

        val bane = item.getEnchantmentLevel(Enchantment.DAMAGE_ARTHROPODS)
        if (bane > 0 && isArthropod(target)) {
            bonus += 2.5 * bane
        }

        return bonus
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isUndead(target: LivingEntity): Boolean {
        return when {
            target.type.name.contains("ZOMBIE")      -> true
            target.type.name.contains("SKELETON")    -> true
            target.type.name.contains("WITHER")      -> true
            target.type.name.contains("PHANTOM")     -> true
            target.type.name.contains("DROWNED")     -> true
            target.type.name.contains("HUSK")        -> true
            target.type.name.contains("STRAY")       -> true
            target.type.name.contains("ZOGLIN")      -> true
            target.type.name.contains("PIGLIN_ZOMB") -> true
            else -> false
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isArthropod(target: LivingEntity): Boolean {
        return when {
            target.type.name.contains("SPIDER")      -> true
            target.type.name.contains("SILVERFISH")  -> true
            target.type.name.contains("ENDERMITE")   -> true
            target.type.name.contains("BEE")         -> true
            else -> false
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getVanillaReach(): Double {
        val perItem = getSettings()?.get("vanilla-reach")
        if (perItem is Number) return perItem.toDouble()
        return NeuroTech.instance.tuningConfig.resonatorVanillaReach
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getMaxLookAngle(): Double {
        val perItem = getSettings()?.get("long-attack-face-angle")
        if (perItem is Number) return perItem.toDouble()
        return NeuroTech.instance.tuningConfig.resonatorMaxLookAngle
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    override fun onAttack(player: Player, victim: LivingEntity, item: ItemStack, event: EntityDamageByEntityEvent) {
        if (activeAbility.getOrDefault(player.uniqueId, 0) > System.currentTimeMillis()) {
            event.damage = calculateRealDamage(player, item, victim)
            spawnHitAnimation(victim)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnHitAnimation(target: LivingEntity) {
        val loc = target.location.clone().add(0.0, 1.2, 0.0)
        val w = target.world

        w.spawnParticle(Particle.SWEEP_ATTACK, loc, 7, 0.45, 0.35, 0.45, 0.0)
        w.spawnParticle(Particle.CRIT, loc, 28, 0.55, 0.55, 0.55, 0.35)

        val radius = 1.15
        for (i in 0 until 26) {
            val a = i * PI * 2 / 26
            w.spawnParticle(Particle.CRIT_MAGIC, loc.clone().add(cos(a) * radius, 0.2, sin(a) * radius), 1, 0.0, 0.0, 0.0, 0.12)
        }

        w.playSound(loc, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.25f, 0.55f)
        w.playSound(loc, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.85f)
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {
        if (event.action.name.contains("RIGHT_CLICK")) {
            val uuid = player.uniqueId
            val cooldownKey = getAbilityCooldownKey()
            if (activeAbility.getOrDefault(uuid, 0) <= System.currentTimeMillis()) {
                if (!CooldownManager.checkAndSet(player, id, cooldownKey)) return
                activeAbility[uuid] = System.currentTimeMillis() + (getDouble("long-attack-duration", 15.0) * 1000.0).toLong()

                player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.resonator.long_attack"))
                player.playSound(player.location, Sound.BLOCK_ANVIL_LAND, 1f, 0.5f)
                Bukkit.getPluginManager().callEvent(NeuroAbilityUseEvent(player, id, item, "interact", null))
            }
        }
    }
}
