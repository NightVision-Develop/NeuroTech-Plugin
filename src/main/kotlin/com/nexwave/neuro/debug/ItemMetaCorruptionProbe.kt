package com.nexwave.neuro.debug

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import org.bukkit.Bukkit
import org.bukkit.ChatColor
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * TEMP DEBUG — ловит момент, когда у PLAYER_HEAD / энергоблока слетает имя/лор.
 * Удалить после нахождения бага.
 */
object ItemMetaCorruptionProbe : Listener {
    const val ENABLED = false
    private const val TAG = "[META-PROBE]"

    private val seq = AtomicInteger(0)
    private val pendingByPlayer = ConcurrentHashMap<UUID, ProbeSession>()

    data class Snap(
        val slot: String,
        val type: String,
        val amount: Int,
        val hasMeta: Boolean,
        val hasDisplayName: Boolean,
        val displayName: String?,
        val strippedName: String?,
        val loreLines: Int,
        val lorePreview: String,
        val customModelData: Int?,
        val customItemId: String?,
        val uniqueItemId: String?,
        val hasSkullProfile: Boolean,
        val identity: Int
    ) {
        fun signature(): String =
            "type=$type name='${strippedName ?: "<none>"}' hasDisplay=$hasDisplayName " +
                "rawLen=${displayName?.length ?: -1} lore=$loreLines cmd=$customModelData id=$customItemId"
    }

    data class ProbeSession(
        val id: Int,
        val playerName: String,
        val eventLabel: String,
        val before: Map<String, Snap>
    )

    fun logWrite(source: String, item: ItemStack?, detail: String = "") {
        if (!ENABLED || item == null || !isTracked(item)) return
        val snap = snapshot("write", item)
        warn(
            "WRITE source=$source $detail | ${snap.signature()} | rawName=${snap.displayName} | " +
                "caller=${callerHint()}"
        )
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    fun onClickLowest(event: InventoryClickEvent) {
        if (!ENABLED) return
        val player = event.whoClicked as? Player ?: return
        if (!inventoryHasTracked(player) && !isTracked(event.currentItem) && !isTracked(event.cursor)) {
            return
        }

        val id = seq.incrementAndGet()
        val label =
            "CLICK id=$id action=${event.action} click=${event.click} slot=${event.slot} " +
                "raw=${event.rawSlot} slotType=${event.slotType} " +
                "top=${event.view.topInventory.type} cancelled=${event.isCancelled} " +
                "current=${brief(event.currentItem)} cursor=${brief(event.cursor)} " +
                "hotbarBtn=${event.hotbarButton}"
        val before = capturePlayer(player)
        pendingByPlayer[player.uniqueId] = ProbeSession(id, player.name, label, before)
        info("BEFORE $label")
        dump(before)
        scheduleRechecks(player, id, label, before)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    fun onClickMonitor(event: InventoryClickEvent) {
        if (!ENABLED) return
        val player = event.whoClicked as? Player ?: return
        val session = pendingByPlayer[player.uniqueId] ?: return
        compareAndLog(player, session, "MONITOR cancelled=${event.isCancelled}", session.before)
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    fun onDragLowest(event: InventoryDragEvent) {
        if (!ENABLED) return
        val player = event.whoClicked as? Player ?: return
        if (!inventoryHasTracked(player) && !isTracked(event.oldCursor) && !isTracked(event.cursor)) {
            return
        }

        val id = seq.incrementAndGet()
        val label =
            "DRAG id=$id type=${event.type} rawSlots=${event.rawSlots} " +
                "top=${event.view.topInventory.type} cancelled=${event.isCancelled} " +
                "oldCursor=${brief(event.oldCursor)} cursor=${brief(event.cursor)}"
        val before = capturePlayer(player)
        pendingByPlayer[player.uniqueId] = ProbeSession(id, player.name, label, before)
        info("BEFORE $label")
        dump(before)
        scheduleRechecks(player, id, label, before)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    fun onDragMonitor(event: InventoryDragEvent) {
        if (!ENABLED) return
        val player = event.whoClicked as? Player ?: return
        val session = pendingByPlayer[player.uniqueId] ?: return
        compareAndLog(player, session, "MONITOR cancelled=${event.isCancelled}", session.before)
    }

    private fun scheduleRechecks(
        player: Player,
        id: Int,
        label: String,
        before: Map<String, Snap>
    ) {
        val plugin = NeuroTech.instance
        for (delay in listOf(0L, 1L, 2L, 5L)) {
            Bukkit.getScheduler().runTaskLater(
                plugin,
                Runnable {
                    if (!player.isOnline) return@Runnable
                    val session = pendingByPlayer[player.uniqueId]
                    if (session == null || session.id != id) return@Runnable
                    compareAndLog(player, session, "TICK+$delay", before)
                    if (delay == 5L) {
                        pendingByPlayer.remove(player.uniqueId, session)
                    }
                },
                delay
            )
        }
    }

    private fun compareAndLog(
        player: Player,
        session: ProbeSession,
        phase: String,
        before: Map<String, Snap>
    ) {
        val after = capturePlayer(player)
        val corruptions = findCorruptions(before, after)
        if (corruptions.isEmpty()) {
            info("OK phase=$phase session=${session.id} player=${player.name}")
            return
        }
        warn("CORRUPTION phase=$phase session=${session.id} player=${player.name}")
        warn("EVENT ${session.eventLabel}")
        for (line in corruptions) {
            warn("  $line")
        }
        warn("AFTER dump:")
        dump(after)
    }

    private fun findCorruptions(before: Map<String, Snap>, after: Map<String, Snap>): List<String> {
        val out = mutableListOf<String>()
        val beforeById = indexByStableId(before)
        val afterById = indexByStableId(after)

        // Только реальное ухудшение meta у того же unique/custom item.
        for ((id, b) in beforeById) {
            val a = afterById[id]
            if (a == null) {
                if (b.loreLines > 0 && !nameMissing(b)) {
                    out += "DISAPPEARED $id from ${b.slot} while healthy ${b.signature()}"
                }
                continue
            }
            if (nameCollapsed(b, a)) {
                out +=
                    "NAME_COLLAPSE $id ${b.slot}->${a.slot} " +
                        "beforeName='${b.strippedName}' rawBefore='${escape(b.displayName)}' " +
                        "afterName='${a.strippedName}' rawAfter='${escape(a.displayName)}' " +
                        "hasDisplay=${b.hasDisplayName}->${a.hasDisplayName} " +
                        "lore ${b.loreLines}->${a.loreLines}"
            }
            if (b.loreLines > 0 && a.loreLines == 0) {
                out +=
                    "LORE_CLEARED $id ${b.slot}->${a.slot} " +
                        "before=${b.signature()} after=${a.signature()}"
            }
            if (b.customItemId != null && a.customItemId == null) {
                out += "ID_CLEARED $id ${b.slot}->${a.slot} lost custom_item_id"
            }
        }
        return out.distinct()
    }

    private fun indexByStableId(snaps: Map<String, Snap>): Map<String, Snap> {
        val out = LinkedHashMap<String, Snap>()
        for (snap in snaps.values) {
            val id = snap.uniqueItemId?.let { "unique:$it" }
                ?: snap.customItemId?.let { "custom:$it" }
                ?: continue
            out.putIfAbsent(id, snap)
        }
        return out
    }

    private fun sameTrackedItem(a: Snap, b: Snap): Boolean {
        if (a.uniqueItemId != null && a.uniqueItemId == b.uniqueItemId) return true
        if (a.customItemId != null && a.customItemId == b.customItemId) return true
        return false
    }

    private fun nameCollapsed(before: Snap, after: Snap): Boolean {
        return !nameMissing(before) && nameMissing(after)
    }

    private fun nameMissing(snap: Snap): Boolean {
        return snap.strippedName.isNullOrBlank() || isVanillaHeadName(snap.strippedName)
    }

    private fun isVanillaHeadName(name: String?): Boolean {
        if (name.isNullOrBlank()) return true
        val n = name.trim()
        return n.equals("Player Head", ignoreCase = true) ||
            n.equals("Голова игрока", ignoreCase = true) ||
            n.equals("Head", ignoreCase = true)
    }

    private fun escape(value: String?): String {
        if (value == null) return "<null>"
        return value.replace("§", "\\u00a7").replace("\n", "\\n").take(120)
    }

    private fun inventoryHasTracked(player: Player): Boolean {
        val inv = player.inventory
        if (inv.contents.any { isTracked(it) }) return true
        if (isTracked(inv.itemInOffHand)) return true
        if (isTracked(player.itemOnCursor)) return true
        return false
    }

    private fun capturePlayer(player: Player): Map<String, Snap> {
        val out = LinkedHashMap<String, Snap>()
        val inv = player.inventory
        inv.contents.forEachIndexed { index, stack ->
            if (isTracked(stack)) {
                out["inv:$index"] = snapshot("inv:$index", stack!!)
            }
        }
        if (isTracked(inv.itemInOffHand)) {
            out["offhand"] = snapshot("offhand", inv.itemInOffHand)
        }
        val cursor = player.itemOnCursor
        if (isTracked(cursor)) {
            out["cursor"] = snapshot("cursor", cursor)
        }
        return out
    }

    private fun isTracked(item: ItemStack?): Boolean {
        if (item == null || item.type == Material.AIR) return false
        if (item.type == Material.PLAYER_HEAD) return true
        val id = item.itemMeta
            ?.persistentDataContainer
            ?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
            ?: return false
        return id.contains("energyblock", ignoreCase = true)
    }

    private fun snapshot(slot: String, item: ItemStack): Snap {
        val meta = item.itemMeta
        val hasDisplay = meta?.hasDisplayName() == true
        val name = if (hasDisplay) meta?.displayName else null
        val stripped = name?.let { ChatColor.stripColor(it)?.trim() }
        val lore = meta?.lore.orEmpty()
        val lorePreview =
            lore.take(2).joinToString(" | ") { ChatColor.stripColor(it)?.trim().orEmpty() }
        val customId =
            meta?.persistentDataContainer?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        val uniqueId =
            meta?.persistentDataContainer?.get(Keys.UNIQUE_ITEM_ID, PersistentDataType.STRING)
        val skull = meta as? SkullMeta
        return Snap(
            slot = slot,
            type = item.type.name,
            amount = item.amount,
            hasMeta = meta != null,
            hasDisplayName = hasDisplay,
            displayName = name,
            strippedName = stripped,
            loreLines = lore.size,
            lorePreview = lorePreview,
            customModelData = if (meta?.hasCustomModelData() == true) meta.customModelData else null,
            customItemId = customId,
            uniqueItemId = uniqueId,
            hasSkullProfile = skull?.playerProfile != null,
            identity = System.identityHashCode(item)
        )
    }

    private fun brief(item: ItemStack?): String {
        if (item == null || item.type == Material.AIR) return "AIR"
        if (!isTracked(item)) return item.type.name
        return snapshot("x", item).signature()
    }

    private fun dump(map: Map<String, Snap>) {
        if (map.isEmpty()) {
            info("  (no tracked stacks)")
            return
        }
        for ((slot, snap) in map) {
            info(
                "  $slot -> ${snap.signature()} amount=${snap.amount} " +
                    "skullProfile=${snap.hasSkullProfile} unique=${snap.uniqueItemId} " +
                    "ident=${snap.identity} lorePreview=${snap.lorePreview} " +
                    "raw='${escape(snap.displayName)}'"
            )
            if (nameMissing(snap) && snap.customItemId?.contains("energyblock") == true) {
                warn(
                    "  !! NAME ALREADY MISSING on ${snap.customItemId} at $slot " +
                        "(client will show vanilla Player Head). lore=${snap.loreLines} still present."
                )
            }
        }
    }

    private fun callerHint(): String {
        return Throwable()
            .stackTrace
            .asSequence()
            .map { "${it.className}.${it.methodName}:${it.lineNumber}" }
            .filter { !it.contains("ItemMetaCorruptionProbe") }
            .filter { it.contains("com.nexwave.neuro") || it.contains("itemsadder") || it.contains("ItemsAdder") }
            .take(8)
            .joinToString(" <- ")
            .ifBlank { "unknown" }
    }

    private fun info(msg: String) {
        Bukkit.getLogger().info("$TAG $msg")
    }

    private fun warn(msg: String) {
        Bukkit.getLogger().warning("$TAG $msg")
    }
}
