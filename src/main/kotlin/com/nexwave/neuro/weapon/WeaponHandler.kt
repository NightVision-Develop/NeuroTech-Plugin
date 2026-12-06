package com.nexwave.neuro.weapon

import com.nexwave.neuro.items.ItemManager
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerAnimationEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.inventory.ItemStack

/**
 * Обрабатывает профильный сценарий, связанный с модулем оружия.
 */
abstract class WeaponHandler {

    abstract val id : String

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onShoot(player : Player, item: ItemStack, event : Event) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onHit(player: Player, target: Entity?, event: Event) {}

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    open fun onAttack(player: Player, victim: LivingEntity, item: ItemStack, event: EntityDamageByEntityEvent) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onInteract(player: Player, item: ItemStack, event: Event) {}

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    open fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {}

    /**
     * Обрабатывает событие `PlayerInteractEntityEvent` и запускает профильную реакцию модуля.
     */
    open fun onInteractEntity(player: Player, item: ItemStack, event: PlayerInteractEntityEvent) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onSneak(player: Player, item: ItemStack, isDoubleSneak: Boolean) {}

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    open fun onKill(player: Player, victim: LivingEntity, item: ItemStack, event: PlayerDeathEvent) {}

    /**
     * Обрабатывает событие `PlayerAnimationEvent` и запускает профильную реакцию модуля.
     */
    open fun onPlayerAnimation(player: Player, event: PlayerAnimationEvent) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onTick(player: Player, item: ItemStack) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onHeld(player: Player) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onUnheld(player: Player) {}

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getSettings(): Map<String, Any>? = ItemManager.getItemById(id)?.extraSettings

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getDouble(key: String, default: Double): Double {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getInt(key: String, default: Int): Int {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getBoolean(key: String, default: Boolean): Boolean {
        return (getSettings()?.get(key) as? Boolean) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getString(key: String, default: String): String {
        return (getSettings()?.get(key) as? String) ?: default
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    protected fun isCooldownEnabled(): Boolean {
        return getBoolean("cooldown-enabled", true)
    }

    /**
     * Определяет ключ кулдауна для активной способности оружия.
     */
    protected fun getAbilityCooldownKey(): String {
        return if (getSettings()?.containsKey("ability-cooldown") == true) {
            "ability-cooldown"
        } else {
            "cooldown"
        }
    }
}
