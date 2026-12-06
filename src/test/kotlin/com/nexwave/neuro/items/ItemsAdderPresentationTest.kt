package com.nexwave.neuro.items

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.io.StringReader
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta

class ItemsAdderPresentationTest : StringSpec({
    "ItemsAdder name and lore come from NeuroTech items.yml without replacing the stack" {
        val config = YamlConfiguration.loadConfiguration(StringReader("""
            items:
              test_item:
                material: PAPER
                itemsadder-id: nightvision:test_item
                name: "<red>Наше имя"
                lore:
                  - "<gray>Наше описание"
        """.trimIndent()))
        ItemManager.loadItems(config.getConfigurationSection("items")!!)

        val meta = mockk<ItemMeta>(relaxed = true)
        val stack = mockk<ItemStack>(relaxed = true)
        every { stack.itemMeta } returns meta
        val name = slot<Component>()
        val lore = slot<List<Component>>()

        ItemManager.applyItemsAdderPresentation("nightvision:test_item", stack) shouldBe stack

        verify(exactly = 1) { meta.displayName(capture(name)) }
        verify(exactly = 1) { meta.lore(capture(lore)) }
        verify(exactly = 1) { stack.itemMeta = meta }
        val plain = PlainComponentSerializer.plain()
        plain.serialize(name.captured) shouldBe "Наше имя"
        plain.serialize(lore.captured.single()) shouldBe "Наше описание"
    }

    "unmapped ItemsAdder items keep their own metadata" {
        val stack = mockk<ItemStack>(relaxed = true)

        ItemManager.applyItemsAdderPresentation("other:unknown", stack) shouldBe stack

        verify(exactly = 0) { stack.itemMeta = any() }
    }
})
