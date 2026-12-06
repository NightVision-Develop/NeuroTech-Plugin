package com.nexwave.neuro.config.framework

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.logging.Logger

/**
 * Проверяет поведение, связанное с `BaseConfigurationTest`.
 */
class BaseConfigurationTest : StringSpec({

    "reload merges missing defaults without overwriting existing values" {
        val tempDir = Files.createTempDirectory("neuro-config-test")

        try {
            val configFile = tempDir.resolve("config.yml").toFile()
            configFile.writeText(
                """
                permissions:
                  shulker-open: "custom.permission"
                """.trimIndent(),
                StandardCharsets.UTF_8
            )

            val defaultConfig = """
                permissions:
                  shulker-open: "neuro.default.permission"
                runtime:
                  enabled: true
            """.trimIndent()

            val plugin = mockk<JavaPlugin>()
            every { plugin.dataFolder } returns tempDir.toFile()
            every { plugin.logger } returns Logger.getLogger("BaseConfigurationTest")
            every { plugin.getResource("config.yml") } answers {
                ByteArrayInputStream(defaultConfig.toByteArray(StandardCharsets.UTF_8))
            }

            val configuration = TestConfiguration(plugin)
            val reloadResult = configuration.reload()

            val savedConfig = YamlConfiguration.loadConfiguration(configFile)

            reloadResult.fileName shouldBe "config.yml"
            reloadResult.addedEntriesCount shouldBe 1
            reloadResult.addedPaths shouldBe listOf("runtime.enabled")
            configuration.shulkerOpenPermission shouldBe "custom.permission"
            configuration.runtimeEnabled shouldBe true
            savedConfig.getString("permissions.shulker-open") shouldBe "custom.permission"
            savedConfig.getBoolean("runtime.enabled") shouldBe true
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
})

/**
 * Проверяет поведение, связанное с `TestConfiguration`.
 */
private class TestConfiguration(plugin: JavaPlugin) : BaseConfiguration(plugin, "config.yml") {

    @ConfigPath("permissions.shulker-open")
    var shulkerOpenPermission: String = "fallback.permission"

    @ConfigPath("runtime.enabled")
    var runtimeEnabled: Boolean = false
}
