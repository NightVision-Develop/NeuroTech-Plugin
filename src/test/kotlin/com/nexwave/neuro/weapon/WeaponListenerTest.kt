package com.nexwave.neuro.weapon

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.combat.WeaponSwapManager
import com.nexwave.neuro.config.SneakConfig
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import java.util.UUID

/**
 * Проверяет поведение, связанное с `WeaponListenerTest`.
 */
class WeaponListenerTest : StringSpec({

    "override cache distinguishes overloaded weapon handler methods" {
        val listener = WeaponListener()
        val handler = EventSpecificInteractHandler()
        val method = WeaponListener::class.java.declaredMethods.first { it.name == "hasOverridden" }.apply {
            isAccessible = true
        }

        val genericOverride = method.invoke(
            listener,
            handler,
            "onInteract",
            arrayOf(Player::class.java, ItemStack::class.java, Event::class.java)
        ) as Boolean

        val interactOverride = method.invoke(
            listener,
            handler,
            "onInteract",
            arrayOf(Player::class.java, ItemStack::class.java, PlayerInteractEvent::class.java)
        ) as Boolean

        genericOverride shouldBe false
        interactOverride shouldBe true
    }

    "pre-cancelled sword right click in air still activates unless the region blocks it" {
        val plugin = mockk<NeuroTech>()
        val config = mockk<SneakConfig>()
        val player = mockk<Player>()
        val item = mockk<ItemStack>()
        val event = mockk<PlayerInteractEvent>()
        val handler = CountingInteractHandler()

        mockkObject(NeuroTech.Companion, ItemManager, UniqueItemRegionGuard, WeaponRegistry, WeaponSwapManager)
        try {
            every { NeuroTech.instance } returns plugin
            every { plugin.sneakConfig } returns config
            every { config.weaponInteractEnabled } returns true
            every { config.weaponRightClickAir } returns true
            every { config.weaponInteractTaps } returns 1
            every { config.weaponInteractWindowMs } returns 300
            every { player.uniqueId } returns UUID.randomUUID()
            every { event.player } returns player
            every { item.type } returns Material.DIAMOND_SWORD
            every { event.item } returns item
            every { event.hand } returns EquipmentSlot.HAND
            every { event.action } returns Action.RIGHT_CLICK_AIR
            every { event.isCancelled } returns true
            every { event.useItemInHand() } returns Event.Result.DEFAULT
            every { ItemManager.resolveCustomItemId(item) } returns handler.id
            every { ItemManager.getItemById(handler.id) } returns null
            every { WeaponRegistry.getWeapon(handler.id) } returns handler
            every { WeaponSwapManager.onAbilityUsed(player, item) } returns Unit
            every { UniqueItemRegionGuard.denyAndNotify(player, item) } returns false

            WeaponListener().onInteract(event)
            handler.interactions shouldBe 1

            every { event.useItemInHand() } returns Event.Result.DENY
            WeaponListener().onInteract(event)
            handler.interactions shouldBe 1

            every { event.useItemInHand() } returns Event.Result.DEFAULT
            every { UniqueItemRegionGuard.denyAndNotify(player, item) } returns true
            WeaponListener().onInteract(event)
            handler.interactions shouldBe 1
        } finally {
            unmockkObject(NeuroTech.Companion, ItemManager, UniqueItemRegionGuard, WeaponRegistry, WeaponSwapManager)
        }
    }
})

/**
 * Проверяет поведение, связанное с `EventSpecificInteractHandler`.
 */
private class EventSpecificInteractHandler : WeaponHandler() {
    override val id: String = "test_weapon"

    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {}
}

private class CountingInteractHandler : WeaponHandler() {
    override val id = "test_sword"
    var interactions = 0

    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {
        interactions++
    }
}
