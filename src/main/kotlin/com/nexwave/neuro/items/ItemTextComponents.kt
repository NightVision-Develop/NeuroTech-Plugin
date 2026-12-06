package com.nexwave.neuro.items

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.inventory.meta.ItemMeta

/** Writes item text with Paper's Adventure ItemMeta API, without a legacy text round trip. */
object ItemTextComponents {
    private const val LORE_SEPARATOR = "\u0000"
    private const val OLD_STORED_LORE_PREFIX = "bungee-json-v1:"
    private val gson = GsonComponentSerializer.gson()
    private val legacy = LegacyComponentSerializer.legacySection()
    private val colors = mapOf(
        "black" to 0x000000, "dark_blue" to 0x0000AA, "dark_green" to 0x00AA00,
        "dark_aqua" to 0x00AAAA, "dark_red" to 0xAA0000, "dark_purple" to 0xAA00AA,
        "gold" to 0xFFAA00, "gray" to 0xAAAAAA, "dark_gray" to 0x555555,
        "blue" to 0x5555FF, "green" to 0x55FF55, "aqua" to 0x55FFFF,
        "red" to 0xFF5555, "light_purple" to 0xFF55FF, "yellow" to 0xFFFF55,
        "white" to 0xFFFFFF
    )
    private val decorations = mapOf(
        "b" to TextDecoration.BOLD, "bold" to TextDecoration.BOLD,
        "i" to TextDecoration.ITALIC, "italic" to TextDecoration.ITALIC,
        "u" to TextDecoration.UNDERLINED, "underlined" to TextDecoration.UNDERLINED,
        "st" to TextDecoration.STRIKETHROUGH, "strikethrough" to TextDecoration.STRIKETHROUGH,
        "obf" to TextDecoration.OBFUSCATED, "obfuscated" to TextDecoration.OBFUSCATED
    )
    private val hexPattern = Regex("#[0-9a-fA-F]{6}")

    private data class Format(val color: TextColor? = null, val decorations: Set<TextDecoration> = emptySet()) {
        fun apply(text: String): Component {
            var result: Component = Component.text(text)
            if (color != null) result = result.color(color)
            for (decoration in decorations) result = result.decoration(decoration, true)
            return result
        }
    }

    fun parse(text: String): Component {
        val result = Component.text().decoration(TextDecoration.ITALIC, false)
        val stack = mutableListOf<Pair<String, Format>>()
        val buffer = StringBuilder()
        var format = Format()
        var index = 0

        fun flush() {
            if (buffer.isNotEmpty()) {
                result.append(format.apply(buffer.toString()))
                buffer.setLength(0)
            }
        }

        while (index < text.length) {
            if (text[index] != '<') {
                buffer.append(text[index++])
                continue
            }
            val end = text.indexOf('>', index + 1)
            if (end < 0) {
                buffer.append(text[index++])
                continue
            }
            val tag = text.substring(index + 1, end).lowercase()
            if (tag.startsWith("gradient:")) {
                val close = text.indexOf("</gradient>", end + 1, ignoreCase = true)
                val gradientColors = tag.removePrefix("gradient:").split(':')
                if (close >= 0 && gradientColors.size >= 2 && gradientColors.all(hexPattern::matches)) {
                    flush()
                    appendGradient(result, text.substring(end + 1, close), gradientColors.map { it.drop(1).toInt(16) }, format)
                    index = close + "</gradient>".length
                    continue
                }
            }
            val normalized = tag.removePrefix("/")
            val color = colors[tag] ?: if (hexPattern.matches(tag)) tag.drop(1).toInt(16) else null
            val decoration = decorations[tag]
            when {
                tag == "reset" -> {
                    flush()
                    format = Format()
                    stack.clear()
                }
                tag.startsWith("/") -> {
                    val position = stack.indexOfLast {
                        it.first == normalized ||
                            (normalized == "color" && it.first.startsWith("color:")) ||
                            (decorations[normalized] != null && decorations[it.first] == decorations[normalized])
                    }
                    if (position >= 0) {
                        flush()
                        format = stack[position].second
                        stack.subList(position, stack.size).clear()
                    } else {
                        buffer.append(text, index, end + 1)
                    }
                }
                color != null || (tag.startsWith("color:") && hexPattern.matches(tag.removePrefix("color:"))) -> {
                    flush()
                    stack.add(tag to format)
                    val rgb = color ?: tag.removePrefix("color:").drop(1).toInt(16)
                    format = format.copy(color = TextColor.color(rgb))
                }
                decoration != null -> {
                    flush()
                    stack.add(tag to format)
                    format = format.copy(decorations = format.decorations + decoration)
                }
                else -> buffer.append(text, index, end + 1)
            }
            index = end + 1
        }
        flush()
        return result.build()
    }

    private fun appendGradient(result: TextComponent.Builder, text: String, colors: List<Int>, base: Format) {
        val points = mutableListOf<Pair<String, Set<TextDecoration>>>()
        val active = base.decorations.toMutableSet()
        var index = 0
        while (index < text.length) {
            if (text[index] == '<') {
                val end = text.indexOf('>', index + 1)
                if (end >= 0) {
                    val tag = text.substring(index + 1, end).lowercase()
                    val decoration = decorations[tag.removePrefix("/")]
                    if (decoration != null) {
                        if (tag.startsWith('/')) active.remove(decoration) else active.add(decoration)
                        index = end + 1
                        continue
                    }
                }
            }
            val point = Character.codePointAt(text, index)
            points.add(String(Character.toChars(point)) to active.toSet())
            index += Character.charCount(point)
        }
        for ((position, entry) in points.withIndex()) {
            val progress = if (points.size <= 1) 0.0 else position.toDouble() / (points.size - 1)
            val scaled = progress * (colors.size - 1)
            val segment = scaled.toInt().coerceAtMost(colors.size - 2)
            val fraction = scaled - segment
            val rgb = (0..2).fold(0) { value, channel ->
                val shift = (2 - channel) * 8
                val first = colors[segment] shr shift and 0xff
                val last = colors[segment + 1] shr shift and 0xff
                value or ((first + (last - first) * fraction).toInt().coerceIn(0, 255) shl shift)
            }
            result.append(Format(TextColor.color(rgb), entry.second).apply(entry.first))
        }
    }

    fun encodeStoredLore(lines: List<Component>): ByteArray {
        val output = ByteArrayOutputStream()
        DeflaterOutputStream(output).use { zipped ->
            zipped.write(lines.joinToString(LORE_SEPARATOR, transform = gson::serialize).toByteArray(StandardCharsets.UTF_8))
        }
        return output.toByteArray()
    }

    fun decodeStoredLore(value: ByteArray): List<Component> {
        val payload = InflaterInputStream(ByteArrayInputStream(value)).use { it.readBytes().toString(StandardCharsets.UTF_8) }
        return if (payload.isEmpty()) emptyList() else payload.split(LORE_SEPARATOR).map(gson::deserialize)
    }

    /** Read only: old items are rewritten as compressed Adventure lore on their next update. */
    fun decodeStoredLore(value: String): List<Component> {
        if (value.startsWith(OLD_STORED_LORE_PREFIX)) {
            val payload = value.removePrefix(OLD_STORED_LORE_PREFIX)
            return if (payload.isEmpty()) emptyList() else payload.split(LORE_SEPARATOR).map(gson::deserialize)
        }
        return if (value.isEmpty()) emptyList() else value.split(LORE_SEPARATOR).map(legacy::deserialize)
    }

    fun setName(meta: ItemMeta, text: String) {
        meta.displayName(parse(text))
    }

    fun setLore(meta: ItemMeta, lines: List<String>) {
        meta.lore(lines.map(::parse))
    }

    fun appendLore(meta: ItemMeta, line: String) {
        val lore = meta.lore()?.toMutableList() ?: mutableListOf()
        lore.add(parse(line))
        meta.lore(lore)
    }

    fun copyName(source: ItemMeta, target: ItemMeta) {
        if (source.hasDisplayName()) target.displayName(source.displayName())
    }

    fun copyLore(source: ItemMeta, target: ItemMeta) {
        if (source.hasLore()) target.lore(source.lore())
    }
}
