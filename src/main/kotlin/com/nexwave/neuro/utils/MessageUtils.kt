package com.nexwave.neuro.utils

import net.md_5.bungee.api.ChatMessageType
import net.md_5.bungee.api.chat.TextComponent
import org.bukkit.ChatColor
import org.bukkit.entity.Player

/** Converts the MiniMessage-style colors used in config files to legacy Minecraft color codes. */
object ColorUtils {
    private data class Style(val color: String = "", val formats: Set<Char> = emptySet()) {
        fun prefix(): String = color + formats.joinToString("") { "§$it" }
    }

    private val namedColors = mapOf(
        "black" to '0', "dark_blue" to '1', "dark_green" to '2', "dark_aqua" to '3',
        "dark_red" to '4', "dark_purple" to '5', "gold" to '6', "gray" to '7',
        "dark_gray" to '8', "blue" to '9', "green" to 'a', "aqua" to 'b',
        "red" to 'c', "light_purple" to 'd', "yellow" to 'e', "white" to 'f'
    )
    private val formats = mapOf(
        "b" to 'l', "bold" to 'l', "italic" to 'o', "i" to 'o',
        "underlined" to 'n', "strikethrough" to 'm', "obfuscated" to 'k'
    )
    private val hexPattern = Regex("#[0-9a-fA-F]{6}")

    fun process(text: String): String {
        val input = ChatColor.translateAlternateColorCodes('&', text)
        val output = StringBuilder()
        val stack = mutableListOf<Pair<String, Style>>()
        var style = Style()
        var dirty = false
        var index = 0

        fun writePrefix() {
            if (!dirty) return
            output.append("§r").append(style.prefix())
            dirty = false
        }

        while (index < input.length) {
            if (input[index] != '<') {
                writePrefix()
                output.append(input[index++])
                continue
            }
            val end = input.indexOf('>', index + 1)
            if (end < 0) {
                writePrefix()
                output.append(input[index++])
                continue
            }
            val tag = input.substring(index + 1, end).lowercase()
            if (tag.startsWith("gradient:")) {
                val close = input.indexOf("</gradient>", end + 1, ignoreCase = true)
                val colors = tag.removePrefix("gradient:").split(':')
                if (close >= 0 && colors.size >= 2 && colors.all { hexPattern.matches(it) }) {
                    val inner = input.substring(end + 1, close)
                    appendGradient(output, inner, colors, style)
                    dirty = true
                    index = close + "</gradient>".length
                    continue
                }
            }
            val normalized = tag.removePrefix("/")
            when {
                tag == "reset" -> {
                    style = Style()
                    stack.clear()
                    dirty = true
                }
                tag.startsWith("/") -> {
                    val position = stack.indexOfLast {
                        it.first == normalized ||
                            (normalized == "color" && it.first.startsWith("color:")) ||
                            (formats[normalized] != null && formats[it.first] == formats[normalized])
                    }
                    if (position >= 0) {
                        style = stack[position].second
                        stack.subList(position, stack.size).clear()
                        dirty = true
                    } else {
                        writePrefix()
                        output.append(input, index, end + 1)
                    }
                }
                namedColors.containsKey(tag) || hexPattern.matches(tag) ||
                    (tag.startsWith("color:") && hexPattern.matches(tag.removePrefix("color:"))) -> {
                    stack.add(tag to style)
                    val color = when {
                        namedColors.containsKey(tag) -> "§${namedColors.getValue(tag)}"
                        tag.startsWith("color:") -> hexCode(tag.removePrefix("color:"))
                        else -> hexCode(tag)
                    }
                    style = style.copy(color = color)
                    dirty = true
                }
                formats.containsKey(tag) -> {
                    stack.add(tag to style)
                    style = style.copy(formats = style.formats + formats.getValue(tag))
                    dirty = true
                }
                else -> {
                    writePrefix()
                    output.append(input, index, end + 1)
                }
            }
            index = end + 1
        }
        writePrefix()
        return output.toString()
    }

    private fun hexCode(hex: String): String = buildString(14) {
        append("§x")
        hex.drop(1).forEach { append('§').append(it) }
    }

    private fun appendGradient(output: StringBuilder, text: String, colors: List<String>, style: Style) {
        val points = mutableListOf<Pair<Int, Set<Char>>>()
        val activeFormats = style.formats.toMutableSet()
        var position = 0
        while (position < text.length) {
            if (text[position] == '<') {
                val end = text.indexOf('>', position + 1)
                if (end >= 0) {
                    val tag = text.substring(position + 1, end).lowercase()
                    val format = formats[tag.removePrefix("/")]
                    if (format != null) {
                        if (tag.startsWith('/')) activeFormats.remove(format) else activeFormats.add(format)
                        position = end + 1
                        continue
                    }
                }
            }
            val point = Character.codePointAt(text, position)
            points.add(point to activeFormats.toSet())
            position += Character.charCount(point)
        }
        for ((index, entry) in points.withIndex()) {
            val (point, pointFormats) = entry
            val progress = if (points.size <= 1) 0.0 else index.toDouble() / (points.size - 1)
            val segment = (progress * (colors.size - 1)).coerceAtMost((colors.size - 2).toDouble()).toInt()
            val fraction = progress * (colors.size - 1) - segment
            val start = colors[segment].drop(1).toInt(16)
            val end = colors[segment + 1].drop(1).toInt(16)
            val rgb = (0..2).fold(0) { value, channel ->
                val shift = (2 - channel) * 8
                val first = start shr shift and 0xff
                val last = end shr shift and 0xff
                value or ((first + (last - first) * fraction).toInt().coerceIn(0, 255) shl shift)
            }
            output.append(hexCode("#%06X".format(rgb))).append(pointFormats.joinToString("") { "§$it" })
            output.appendCodePoint(point)
        }
    }
}

fun String.colorize(): String = ColorUtils.process(this)

fun List<String>.colorize(): List<String> = map { it.colorize() }

fun Player.sendActionBarCompat(text: String) {
    spigot().sendMessage(ChatMessageType.ACTION_BAR, *TextComponent.fromLegacyText(text.colorize()))
}
