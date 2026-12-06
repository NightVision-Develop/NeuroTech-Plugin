package com.nexwave.neuro.items

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeInstance
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory

/**
 * Проверяет поведение, связанное с `ItemManagerAttackSpeedTest`.
 */
class ItemManagerAttackSpeedTest : StringSpec({

    "custom tools without attack speed config do not get an extra held modifier" {
        val customItem = CustomItem(
            id = "pickaxe_deconstructor",
            material = Material.DIAMOND_PICKAXE,
            name = "Decompiler",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = emptyMap()
        )

        ItemManager.resolveHeldAttackSpeedModifier(customItem, Material.DIAMOND_PICKAXE) shouldBe null
    }

    "attack-speed-bonus applies only the configured delta" {
        val customItem = CustomItem(
            id = "test_pickaxe",
            material = Material.NETHERITE_PICKAXE,
            name = "Test Pickaxe",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf("attack-speed-bonus" to 0.4)
        )

        ItemManager.resolveHeldAttackSpeedModifier(customItem, Material.NETHERITE_PICKAXE) shouldBe (0.4 plusOrMinus 1.0E-9)
    }

    "attack-speed-final reaches the requested total speed for a tool" {
        val customItem = CustomItem(
            id = "test_pickaxe",
            material = Material.NETHERITE_PICKAXE,
            name = "Test Pickaxe",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf("attack-speed-final" to 4.0)
        )

        ItemManager.resolveHeldAttackSpeedModifier(customItem, Material.NETHERITE_PICKAXE) shouldBe (2.8 plusOrMinus 1.0E-9)
    }

    "attack-speed-final compensates for the actual held material" {
        val customItem = CustomItem(
            id = "test_weapon",
            material = Material.NETHERITE_SWORD,
            name = "Test Weapon",
            modelData = 0,
            lore = emptyList(),
            effectSettings = null,
            extraSettings = mapOf("attack-speed-final" to 1.6)
        )

        ItemManager.resolveHeldAttackSpeedModifier(customItem, Material.STICK) shouldBe (-2.4 plusOrMinus 1.0E-9)
    }

    "held combat attribute sync does not rewrite the main hand item stack" {
        val player = mockk<Player>()
        val inventory = mockk<PlayerInventory>(relaxed = true)
        val attribute = mockk<AttributeInstance>()
        val item = ItemStack(Material.NETHERITE_INGOT)

        every { player.getAttribute(Attribute.GENERIC_ATTACK_SPEED) } returns attribute
        every { attribute.modifiers } returns emptySet()
        every { player.inventory } returns inventory
        every { inventory.itemInMainHand } returns item

        ItemManager.syncHeldCombatAttributes(player)

        verify(exactly = 0) { inventory.setItemInMainHand(any()) }
    }

    "configured lore merge preserves external lines appended by other plugins" {
        val configuredLore = listOf("§7Базовое описание", "§dСпособность")
        val currentLore = configuredLore + "§7Владелец: §dNilsson03"

        ItemManager.mergeConfiguredLore(currentLore, configuredLore) shouldBe currentLore
    }

    "configured lore merge restores base lore without dropping external owner line" {
        val configuredLore = listOf("§7Базовое описание", "§dСпособность")
        val currentLore = listOf("§7Владелец: §dNilsson03")

        ItemManager.mergeConfiguredLore(currentLore, configuredLore) shouldBe
            configuredLore + "§7Владелец: §dNilsson03"
    }
})
