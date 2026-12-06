package com.nexwave.neuro.hud

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.bukkit.entity.Player
import java.util.UUID
import java.util.logging.Logger

class ArmorDurabilityHudTest : StringSpec({

    "durability is converted to the expected STATUS value" {
        ArmorDurabilityHud.calculateStatusValue(2000, 2000, 10) shouldBe 10f
        ArmorDurabilityHud.calculateStatusValue(1000, 2000, 10) shouldBe 5f
        ArmorDurabilityHud.calculateStatusValue(1, 2000, 10) shouldBe 0.5f
        ArmorDurabilityHud.calculateStatusValue(0, 2000, 10) shouldBe 0f
    }

    "STATUS value calculation clamps invalid and oversized durability" {
        ArmorDurabilityHud.calculateStatusValue(2500, 2000, 10) shouldBe 10f
        ArmorDurabilityHud.calculateStatusValue(100, 0, 10) shouldBe 0f
        ArmorDurabilityHud.calculateStatusValue(100, 2000, 0) shouldBe 0f
        ArmorDurabilityHud.calculateStatusValue(-1, 2000, 10) shouldBe 0f
    }

    "controller does not send the same STATUS value more than once" {
        val backend = RecordingArmorHudBackend()
        val controller = ArmorHudController(backend, Logger.getAnonymousLogger())
        val player = player(UUID.randomUUID())

        controller.show(player, "nightvision:neirovisors", 10f)
        controller.show(player, "nightvision:neirovisors", 10f)
        backend.shownValues shouldBe listOf(10f)

        controller.show(player, "nightvision:neirovisors", 9.5f)
        backend.shownValues shouldBe listOf(10f, 9.5f)
    }

    "controller hides a visible HUD only once" {
        val backend = RecordingArmorHudBackend()
        val controller = ArmorHudController(backend, Logger.getAnonymousLogger())
        val player = player(UUID.randomUUID())

        controller.show(player, "nightvision:neirovisors", 5f)
        controller.hide(player)
        controller.hide(player)

        backend.hiddenHudIds shouldBe listOf("nightvision:neirovisors")
    }

    "controller hides an auto-created HUD only once" {
        val backend = RecordingArmorHudBackend()
        val controller = ArmorHudController(backend, Logger.getAnonymousLogger())
        val player = player(UUID.randomUUID())

        controller.hide(player, "nightvision:neirovisors")
        controller.hide(player, "nightvision:neirovisors")

        backend.hiddenHudIds shouldBe listOf("nightvision:neirovisors")
    }

    "failed HUD lookup is throttled and can be retried" {
        var currentTime = 1_000L
        val backend = RecordingArmorHudBackend(
            showResult = HudOperationResult(HudOperationStatus.HUD_NOT_FOUND, "missing")
        )
        val controller = ArmorHudController(
            backend,
            Logger.getAnonymousLogger(),
            now = { currentTime }
        )
        val player = player(UUID.randomUUID())

        controller.show(player, "nightvision:neirovisors", 10f)
        controller.show(player, "nightvision:neirovisors", 10f)
        backend.shownValues.size shouldBe 1

        currentTime = 6_000L
        controller.show(player, "nightvision:neirovisors", 10f)
        backend.shownValues.size shouldBe 2
    }
})

private fun player(uuid: UUID): Player {
    return mockk<Player>().also { player ->
        every { player.uniqueId } returns uuid
    }
}

private class RecordingArmorHudBackend(
    private val showResult: HudOperationResult = HudOperationResult(HudOperationStatus.SUCCESS),
    private val hideResult: HudOperationResult = HudOperationResult(HudOperationStatus.SUCCESS)
) : ArmorHudBackend {
    val shownValues = mutableListOf<Float>()
    val hiddenHudIds = mutableListOf<String>()

    override fun show(player: Player, hudId: String, value: Float): HudOperationResult {
        shownValues += value
        return showResult
    }

    override fun hide(player: Player, hudId: String): HudOperationResult {
        hiddenHudIds += hudId
        return hideResult
    }
}
