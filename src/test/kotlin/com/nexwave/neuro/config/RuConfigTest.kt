package com.nexwave.neuro.config

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.bukkit.plugin.java.JavaPlugin
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.logging.Logger

/**
 * Проверяет поведение, связанное с локализацией `ru.yml`.
 */
class RuConfigTest : StringSpec({

    "getNeirovisorName resolves localized names by item prefix and falls back to raw id" {
        val tempDir = Files.createTempDirectory("neuro-ru-config-test")

        try {
            val yaml = """
                neirovisor:
                  speed: "Скоростной нейровизор"
                  power: "Штурмовой нейровизор"
            """.trimIndent()

            tempDir.resolve("ru.yml").toFile().writeText(yaml, StandardCharsets.UTF_8)

            val plugin = mockk<JavaPlugin>()
            every { plugin.dataFolder } returns tempDir.toFile()
            every { plugin.logger } returns Logger.getLogger("RuConfigTest")
            every { plugin.getResource("ru.yml") } answers {
                ByteArrayInputStream(yaml.toByteArray(StandardCharsets.UTF_8))
            }

            val ruConfig = RuConfig(plugin)
            ruConfig.reload()

            ruConfig.getNeirovisorName("speed_neirovisor") shouldBe "Скоростной нейровизор"
            ruConfig.getNeirovisorName("power_helmet") shouldBe "Штурмовой нейровизор"
            ruConfig.getNeirovisorName("unknown_neirovisor") shouldBe "unknown_neirovisor"
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
})
