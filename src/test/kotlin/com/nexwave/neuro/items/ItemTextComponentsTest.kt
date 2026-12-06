package com.nexwave.neuro.items

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.ints.shouldBeLessThan
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer
import net.md_5.bungee.api.chat.TextComponent
import net.md_5.bungee.chat.ComponentSerializer

class ItemTextComponentsTest : StringSpec({
    val gson = GsonComponentSerializer.gson()
    val plain = PlainComponentSerializer.plain()

    "configured gradient is parsed directly into Adventure components" {
        val component = ItemTextComponents.parse(
            "<#A351C6><b>‹</b> <gradient:#6B638F:#9373E0:#374ED2><bold>Ксеонит</gradient>"
        )
        val json = gson.serialize(component)

        plain.serialize(component) shouldBe "‹ Ксеонит"
        json shouldContain "#a351c6"
        json shouldContain "\"bold\":true"
        json.contains("§") shouldBe false
        json.contains("<gradient") shouldBe false
    }

    "old Bungee lore retains rich events and is rewritten compactly" {
        val oldRich = TextComponent("Открыть").apply {
            clickEvent = net.md_5.bungee.api.chat.ClickEvent(
                net.md_5.bungee.api.chat.ClickEvent.Action.OPEN_URL, "https://example.org"
            )
        }
        val old = "bungee-json-v1:" + ComponentSerializer.toString(
            oldRich, TextComponent(" продолжение")
        )
        val restored = ItemTextComponents.decodeStoredLore(old)
        val compressed = ItemTextComponents.encodeStoredLore(restored)
        val decoded = ItemTextComponents.decodeStoredLore(compressed)

        decoded.size shouldBe 1
        decoded.single().children().first().clickEvent() shouldBe ClickEvent.openUrl("https://example.org")
        plain.serialize(decoded.single()) shouldBe "Открыть продолжение"
        compressed.size shouldBeLessThan old.toByteArray().size

        val legacy = ItemTextComponents.decodeStoredLore("§aСтарое\u0000§lОписание")
        legacy.size shouldBe 2
        plain.serialize(legacy[0]) shouldBe "Старое"
        plain.serialize(legacy[1]) shouldBe "Описание"
        val oldHex = ItemTextComponents.decodeStoredLore("§x§A§A§0§0§F§FЦвет").single()
        plain.serialize(oldHex) shouldBe "Цвет"
        gson.serialize(oldHex) shouldContain "#aa00ff"
    }

    "item text is upright unless italic is explicitly configured" {
        val normal = ItemTextComponents.parse("  <aqua>Вода")
        normal.decoration(TextDecoration.ITALIC) shouldBe TextDecoration.State.FALSE

        val italic = ItemTextComponents.parse("<dark_gray><italic>Цитата")
        italic.children().any { it.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE } shouldBe true
    }

    "new lore round trips through compressed Adventure JSON" {
        val lines = listOf(
            Component.text("Блок").clickEvent(ClickEvent.openUrl("https://example.org")),
            ItemTextComponents.parse("<gradient:#ff0000:#0000ff>Длинный текст</gradient>")
        )
        val decoded = ItemTextComponents.decodeStoredLore(ItemTextComponents.encodeStoredLore(lines))
        decoded.map(gson::serialize) shouldBe lines.map(gson::serialize)
    }
})
