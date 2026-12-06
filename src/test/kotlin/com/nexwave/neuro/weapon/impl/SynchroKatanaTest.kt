package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.items.CustomItem
import com.nexwave.neuro.items.ItemManager
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkObject
import io.mockk.verify
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Проверяет поведение, связанное с `SynchroKatanaTest`.
 */
class SynchroKatanaTest : StringSpec({

    beforeSpec {
        mockkObject(ItemManager)
    }

    afterSpec {
        unmockkObject(ItemManager)
    }

    "onTick keeps configured held effects active while the katana is held" {
        val katana = SynchroKatana("sinhro_katana")
        val player = mockk<Player>()
        val item = mockk<ItemStack>(relaxed = true)
        val appliedEffects = mutableListOf<PotionEffect>()

        every { ItemManager.getItemById("sinhro_katana") } returns CustomItem(
            id = "sinhro_katana",
            material = Material.NETHERITE_SWORD,
            name = "Synchro Katana",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf(
                "held-effects" to listOf("FAST_DIGGING:2", "SPEED:1"),
                "held-effect-duration-ticks" to 30
            )
        )
        every { player.addPotionEffect(any<PotionEffect>(), true) } answers {
            appliedEffects.add(invocation.args[0] as PotionEffect)
            true
        }

        katana.onTick(player, item)

        appliedEffects.size shouldBe 2
        appliedEffects[0].type shouldBe PotionEffectType.FAST_DIGGING
        appliedEffects[0].amplifier shouldBe 1
        appliedEffects[0].duration shouldBe 30
        appliedEffects[1].type shouldBe PotionEffectType.SPEED
        appliedEffects[1].amplifier shouldBe 0
        appliedEffects[1].duration shouldBe 30
        verify(exactly = 2) { player.addPotionEffect(any(), true) }
    }

    "onUnheld removes all configured held effects from the player" {
        val katana = SynchroKatana("sinhro_katana")
        val player = mockk<Player>()

        every { ItemManager.getItemById("sinhro_katana") } returns CustomItem(
            id = "sinhro_katana",
            material = Material.NETHERITE_SWORD,
            name = "Synchro Katana",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf("held-effects" to listOf("FAST_DIGGING:1", "SPEED:2"))
        )
        every { player.removePotionEffect(PotionEffectType.FAST_DIGGING) } just runs
        every { player.removePotionEffect(PotionEffectType.SPEED) } just runs

        katana.onUnheld(player)

        verify(exactly = 1) { player.removePotionEffect(PotionEffectType.FAST_DIGGING) }
        verify(exactly = 1) { player.removePotionEffect(PotionEffectType.SPEED) }
    }

    "legacy haste settings still work for old configs" {
        val katana = SynchroKatana("sinhro_katana")
        val player = mockk<Player>()
        val item = mockk<ItemStack>(relaxed = true)
        val effectSlot = slot<PotionEffect>()

        every { ItemManager.getItemById("sinhro_katana") } returns CustomItem(
            id = "sinhro_katana",
            material = Material.NETHERITE_SWORD,
            name = "Synchro Katana",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf(
                "haste-amplifier" to 2,
                "haste-duration" to 3
            )
        )
        every { player.addPotionEffect(capture(effectSlot), true) } returns true
        every { player.removePotionEffect(PotionEffectType.FAST_DIGGING) } just runs

        katana.onTick(player, item)

        effectSlot.captured.type shouldBe PotionEffectType.FAST_DIGGING
        effectSlot.captured.amplifier shouldBe 1
        effectSlot.captured.duration shouldBe 60
    }
})
