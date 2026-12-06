package com.nexwave.neuro.utils

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

class ColorUtilsTest : StringSpec({
    "item name keeps hex colors, bold text and a three point gradient without component serialization" {
        val name = "<#A351C6><b>‹</b><#DD5CB4>♦<#A351C6><b>›</b> <b><gradient:#6B638F:#9373E0:#374ED2>Ксеонит</gradient></b>"
        val colored = name.colorize()

        colored.replace(Regex("§[0-9a-fk-orx]", RegexOption.IGNORE_CASE), "") shouldBe "‹♦› Ксеонит"
        colored shouldContain "§x§a§3§5§1§c§6"
        colored shouldContain "§l‹"
        Regex("§x§6§b§6§3§8§f§lК", RegexOption.IGNORE_CASE).containsMatchIn(colored) shouldBe true
        Regex("§x§3§7§4§e§d§2§lт", RegexOption.IGNORE_CASE).containsMatchIn(colored) shouldBe true
        colored shouldNotContain "<gradient"
    }

    "named colors and legacy ampersand codes remain usable" {
        "<red>Ошибка</red> &aГотово".colorize() shouldContain "§cОшибка§r §aГотово"
    }

    "bold inside a gradient applies only to the marked word" {
        val colored = "<gradient:#FF0000:#0000FF>A<b>B</b>C</gradient>".colorize()
        colored shouldContain "§lB"
        colored shouldNotContain "§lA"
        colored shouldNotContain "§lC"
    }
})
