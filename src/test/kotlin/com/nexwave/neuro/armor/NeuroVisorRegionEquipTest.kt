package com.nexwave.neuro.armor

import com.nexwave.neuro.items.UniqueItemRegionGuard
import com.nexwave.neuro.items.ItemManager
import io.kotest.core.spec.style.StringSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack

class NeuroVisorRegionEquipTest : StringSpec({
    "blocked item interaction is denied before armor slots are changed" {
        val player = mockk<Player>()
        val item = mockk<ItemStack>()
        val event = mockk<PlayerInteractEvent>(relaxed = true)
        every { event.player } returns player
        every { item.type } returns Material.PAPER
        every { event.item } returns item
        every { event.action } returns Action.RIGHT_CLICK_AIR

        mockkObject(ItemManager, UniqueItemRegionGuard)
        try {
            var identityResolved = false
            every { ItemManager.resolveCustomItemId(item) } answers {
                identityResolved = true
                "adaptive_neirovisor"
            }
            every { UniqueItemRegionGuard.denyAndNotify(player, item) } answers { identityResolved }

            ArmorListener().onInteract(event)

            verify(exactly = 1) { event.isCancelled = true }
            verify(exactly = 1) { event.setUseItemInHand(Event.Result.DENY) }
            verify(exactly = 0) { player.inventory }
        } finally {
            unmockkObject(ItemManager, UniqueItemRegionGuard)
        }
    }
})
