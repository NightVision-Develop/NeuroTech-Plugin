package com.nexwave.neuro.hud

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.VirtualArmorDurability
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.EventExecutor
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.util.UUID
import java.util.logging.Logger
import kotlin.math.ceil

/**
 * Отображает виртуальную прочность нейроброни в отдельном HUD ItemsAdder.
 *
 * Все обращения к ItemsAdder выполняются через reflection: NeuroTech остаётся
 * работоспособным, даже если опциональный плагин отсутствует на сервере.
 */
object ArmorDurabilityHud {
    private const val ITEMS_ADDER_PLUGIN = "ItemsAdder"
    private const val LOAD_DATA_EVENT =
        "dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent"

    private var controller: ArmorHudController? = null
    private var loadDataListenerRegistered = false

    /** Обновляет HUD одного игрока согласно надетой нейроброне. */
    fun tick(player: Player) {
        val config = NeuroTech.instance.tuningConfig
        val currentController = controller()
        val hudId = config.armorHudItemsAdderId.trim()

        if (!config.armorHudEnabled) {
            currentController.hide(player, hudId, force = true)
            return
        }

        val state = VirtualArmorDurability.getHudState(player)
        if (state == null) {
            currentController.hide(player, hudId, force = true)
            return
        }

        val segments = config.armorHudSegments.coerceAtLeast(1)
        val value = calculateStatusValue(state.current, state.max, segments)
        currentController.show(player, hudId, value)
    }

    /** Скрывает HUD игрока и забывает его последнее отображённое состояние. */
    fun hide(player: Player) {
        controller()?.hide(
            player,
            NeuroTech.instance.tuningConfig.armorHudItemsAdderId.trim(),
            force = true
        )
    }

    /**
     * Сразу после снятия/смены нейровизора: тик сейчас и ещё раз через 2 тика
     * (ItemsAdder иногда снова показывает HUD после нашего hide).
     */
    fun syncAfterArmorChange(player: Player) {
        tick(player)
        org.bukkit.Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
            if (player.isOnline) tick(player)
        }, 2L)
    }

    /** Удаляет состояние отключившегося игрока без отправки пакетов. */
    fun forget(player: Player) {
        controller?.forget(player.uniqueId)
    }

    /** Скрывает HUD у всех онлайн-игроков и очищает runtime-состояние. */
    fun hideAll() {
        val currentController = controller ?: return
        val hudId = NeuroTech.instance.tuningConfig.armorHudItemsAdderId.trim()
        NeuroTech.instance.server.onlinePlayers.forEach { currentController.hide(it, hudId) }
        currentController.clear()
    }

    /**
     * Скрывает старую конфигурацию HUD перед reload и создаёт адаптер заново при
     * следующем тике.
     */
    fun resetForConfigReload() {
        hideAll()
        controller = null
    }

    /**
     * Сбрасывает кэш после перезагрузки данных ItemsAdder. Старые wrapper-объекты
     * больше не используются, а следующий HUD-тик повторно отправит состояние.
     */
    fun invalidateAfterItemsAdderReload() {
        controller?.invalidate()
    }

    /**
     * Динамически подписывается на ItemsAdderLoadDataEvent, не создавая жёсткой
     * runtime-зависимости от классов ItemsAdder.
     */
    fun registerItemsAdderReloadListener(plugin: NeuroTech) {
        if (loadDataListenerRegistered) return
        if (!plugin.server.pluginManager.isPluginEnabled(ITEMS_ADDER_PLUGIN)) return

        runCatching {
            val eventClass = Class.forName(LOAD_DATA_EVENT).asSubclass(Event::class.java)
            val listener = object : Listener {}
            val executor = EventExecutor { _, _ -> invalidateAfterItemsAdderReload() }
            plugin.server.pluginManager.registerEvent(
                eventClass,
                listener,
                EventPriority.MONITOR,
                executor,
                plugin
            )
            loadDataListenerRegistered = true
        }
    }

    /** Переводит абсолютную прочность в целые и половинные сегменты STATUS HUD. */
    internal fun calculateStatusValue(current: Int, max: Int, segments: Int): Float {
        if (current <= 0 || max <= 0 || segments <= 0) return 0f
        val ratio = current.coerceAtMost(max).toDouble() / max.toDouble()
        val halfSegments = ceil(ratio * segments * 2.0).toInt().coerceIn(1, segments * 2)
        return halfSegments / 2.0f
    }

    private fun controller(): ArmorHudController {
        return controller ?: ArmorHudController(
            backend = ReflectiveItemsAdderHudBackend(NeuroTech.instance),
            logger = NeuroTech.instance.logger
        ).also { controller = it }
    }
}

internal data class HudOperationResult(
    val status: HudOperationStatus,
    val detail: String? = null
)

internal enum class HudOperationStatus {
    SUCCESS,
    ITEMSADDER_UNAVAILABLE,
    PLAYER_NOT_READY,
    HUD_NOT_FOUND,
    ERROR
}

internal interface ArmorHudBackend {
    fun show(player: Player, hudId: String, value: Float): HudOperationResult
    fun hide(player: Player, hudId: String): HudOperationResult
}

/** Управляет состояниями игроков и подавляет повторную отправку одинаковых значений. */
internal class ArmorHudController(
    private val backend: ArmorHudBackend,
    private val logger: Logger,
    private val now: () -> Long = System::currentTimeMillis
) {
    private data class VisibleState(val hudId: String, val value: Float)

    private val visibleStates = mutableMapOf<UUID, VisibleState>()
    private val hiddenHudIds = mutableMapOf<UUID, String>()
    private val warnedFailures = mutableSetOf<String>()
    private var retryAfter = 0L

    fun show(player: Player, hudId: String, value: Float) {
        val desired = VisibleState(hudId, value)
        val previous = visibleStates[player.uniqueId]
        if (previous == desired) return
        if (now() < retryAfter) return

        if (previous != null && previous.hudId != hudId) {
            backend.hide(player, previous.hudId)
            visibleStates.remove(player.uniqueId)
        }

        handleResult(hudId, backend.show(player, hudId, value)) {
            visibleStates[player.uniqueId] = desired
            hiddenHudIds.remove(player.uniqueId)
        }
    }

    fun hide(player: Player, fallbackHudId: String? = null, force: Boolean = false) {
        val uuid = player.uniqueId
        val previous = visibleStates.remove(uuid)
        val hudId = previous?.hudId ?: fallbackHudId?.takeIf(String::isNotBlank) ?: return
        if (!force && hiddenHudIds[uuid] == hudId) return

        // Сбрасываем кэш «уже скрыт», чтобы force/повторный hide реально ушёл в IA.
        hiddenHudIds.remove(uuid)

        handleResult(hudId, backend.hide(player, hudId)) {
            hiddenHudIds[uuid] = hudId
        }
    }

    fun forget(uuid: UUID) {
        visibleStates.remove(uuid)
        hiddenHudIds.remove(uuid)
    }

    fun clear() {
        visibleStates.clear()
        hiddenHudIds.clear()
        retryAfter = 0L
    }

    fun invalidate() {
        visibleStates.clear()
        hiddenHudIds.clear()
        retryAfter = 0L
    }

    private fun handleResult(
        hudId: String,
        result: HudOperationResult,
        onSuccess: () -> Unit = {}
    ) {
        when (result.status) {
            HudOperationStatus.SUCCESS -> {
                retryAfter = 0L
                onSuccess()
            }

            HudOperationStatus.PLAYER_NOT_READY -> Unit

            else -> {
                retryAfter = now() + 5_000L
                warnOnce(hudId, result)
            }
        }
    }

    private fun warnOnce(hudId: String, result: HudOperationResult) {
        val key = "${result.status}:$hudId:${result.detail.orEmpty()}"
        if (!warnedFailures.add(key)) return

        val detail = result.detail?.takeIf(String::isNotBlank)?.let { ": $it" }.orEmpty()
        logger.warning(
            "Armor HUD '$hudId' is unavailable (${result.status.name.lowercase()})$detail. " +
                "Armor durability will not be shown in the actionbar."
        )
    }
}

/** Reflection-адаптер для API ItemsAdder 3.6.6. */
private class ReflectiveItemsAdderHudBackend(
    private val plugin: NeuroTech
) : ArmorHudBackend {
    private data class ApiHandles(
        val holderConstructor: Constructor<*>,
        val holderExists: Method,
        val quantityHudConstructor: Constructor<*>,
        val hudExists: Method,
        val setFloatValue: Method,
        val setVisible: Method,
        val recalculateOffsets: Method,
        val sendUpdate: Method
    )

    private var handles: ApiHandles? = null

    override fun show(player: Player, hudId: String, value: Float): HudOperationResult {
        if (hudId.isBlank()) {
            return HudOperationResult(HudOperationStatus.HUD_NOT_FOUND, "empty HUD id")
        }
        val result = apply(player, hudId) { api, holder, hud ->
            api.setFloatValue.invoke(hud, value)
            api.setVisible.invoke(hud, true)
            api.recalculateOffsets.invoke(holder)
            api.sendUpdate.invoke(holder)
        }

        if (result.status != HudOperationStatus.SUCCESS) return result

        val blockingPermission = listOf(
            "ia.user.hud.bypass.api.*",
            "ia.user.hud.bypass.api.$hudId"
        ).firstOrNull(player::hasPermission)
        return if (blockingPermission != null) {
            HudOperationResult(
                HudOperationStatus.ERROR,
                "player has '$blockingPermission'; ItemsAdder ignores HUD value changes through API"
            )
        } else {
            result
        }
    }

    override fun hide(player: Player, hudId: String): HudOperationResult {
        return apply(player, hudId) { api, holder, hud ->
            runCatching { api.setFloatValue.invoke(hud, 0f) }
            api.setVisible.invoke(hud, false)
            api.recalculateOffsets.invoke(holder)
            api.sendUpdate.invoke(holder)
        }
    }

    private fun apply(
        player: Player,
        hudId: String,
        action: (ApiHandles, Any, Any) -> Unit
    ): HudOperationResult {
        if (!plugin.server.pluginManager.isPluginEnabled("ItemsAdder")) {
            return HudOperationResult(
                HudOperationStatus.ITEMSADDER_UNAVAILABLE,
                "ItemsAdder plugin is not enabled"
            )
        }

        return runCatching {
            val api = resolveHandles()
            val holder = api.holderConstructor.newInstance(player)
            if (api.holderExists.invoke(holder) != true) {
                return@runCatching HudOperationResult(HudOperationStatus.PLAYER_NOT_READY)
            }

            val hud = api.quantityHudConstructor.newInstance(holder, hudId)
            if (api.hudExists.invoke(hud) != true) {
                return@runCatching HudOperationResult(
                    HudOperationStatus.HUD_NOT_FOUND,
                    "add the matching ItemsAdder HUD definition and textures"
                )
            }

            action(api, holder, hud)
            HudOperationResult(HudOperationStatus.SUCCESS)
        }.getOrElse { error ->
            val root = generateSequence(error) { it.cause }.last()
            HudOperationResult(
                HudOperationStatus.ERROR,
                "${root.javaClass.simpleName}: ${root.message.orEmpty()}".trimEnd()
            )
        }
    }

    private fun resolveHandles(): ApiHandles {
        handles?.let { return it }

        val holderClass = Class.forName(
            "dev.lone.itemsadder.api.FontImages.PlayerHudsHolderWrapper"
        )
        val quantityHudClass = Class.forName(
            "dev.lone.itemsadder.api.FontImages.PlayerQuantityHudWrapper"
        )

        return ApiHandles(
            holderConstructor = holderClass.getConstructor(Player::class.java),
            holderExists = holderClass.getMethod("exists"),
            quantityHudConstructor = quantityHudClass.getConstructor(
                holderClass,
                String::class.java
            ),
            hudExists = quantityHudClass.getMethod("exists"),
            setFloatValue = quantityHudClass.getMethod(
                "setFloatValue",
                Float::class.javaPrimitiveType!!
            ),
            setVisible = quantityHudClass.getMethod(
                "setVisible",
                Boolean::class.javaPrimitiveType!!
            ),
            recalculateOffsets = holderClass.getMethod("recalculateOffsets"),
            sendUpdate = holderClass.getMethod("sendUpdate")
        ).also { handles = it }
    }
}
