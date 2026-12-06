package com.nexwave.neuro.potions.listeners

import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.state.PotionStateManager
import com.nexwave.neuro.potions.service.PotionsService
import io.kotest.core.spec.style.StringSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.element
import io.kotest.property.checkAll
import io.mockk.*
import org.bukkit.entity.Player
import java.util.UUID

/**
 * Проверяет поведение, связанное с `PotionNotificationBugTest`.
 */
class PotionNotificationBugTest : StringSpec({

    beforeSpec {

        mockkObject(PotionsService)
        every { PotionsService.getDouble(NeuroPotionType.REVRES, "duration-seconds", any()) } returns 60.0
        every { PotionsService.getDouble(NeuroPotionType.CALIBRATION, "duration-seconds", any()) } returns 60.0
        every { PotionsService.getStringList(any(), "effects", any()) } returns emptyList()
    }

    afterSpec {
        unmockkObject(PotionsService)
    }

    "Property 1: trackDirectPotionState should call trackPotion for REVRES and CALIBRATION potions" {

        val bugConditionPotionTypes = Arb.element(listOf(NeuroPotionType.REVRES, NeuroPotionType.CALIBRATION))
        val durationMultipliers = Arb.double(0.1, 1.0)

        checkAll(10, bugConditionPotionTypes, durationMultipliers) { potionType, durationMultiplier ->

            val mockPlayer = mockk<Player>(relaxed = true)
            val mockContext = mockk<PotionContext>(relaxed = true)
            val playerUuid = UUID.randomUUID()

            every { mockPlayer.uniqueId } returns playerUuid
            every { mockContext.durationMultiplierFor(mockPlayer) } returns durationMultiplier

            mockkObject(PotionStateManager)
            every { PotionStateManager.trackPotion(any(), any(), any()) } just Runs

            val listener = createTestPotionListener()

            val method = PotionListener::class.java.getDeclaredMethod(
                "trackDirectPotionState",
                NeuroPotionType::class.java,
                Collection::class.java,
                PotionContext::class.java
            )
            method.isAccessible = true
            method.invoke(listener, potionType, listOf(mockPlayer), mockContext)

            verify(exactly = 1) {
                PotionStateManager.trackPotion(
                    mockPlayer,
                    potionType,
                    match { duration ->

                        duration > 0.0
                    }
                )
            }

            unmockkObject(PotionStateManager)
            clearMocks(mockPlayer, mockContext)
        }
    }
})

private fun createTestPotionListener(): PotionListener {
    val mockPlugin = mockk<com.nexwave.neuro.NeuroTech>(relaxed = true)
    val mockServer = mockk<org.bukkit.Server>(relaxed = true)
    val mockScheduler = mockk<org.bukkit.scheduler.BukkitScheduler>(relaxed = true)
    val mockLogger = mockk<java.util.logging.Logger>(relaxed = true)
    val mockPotionsConfig = mockk<com.nexwave.neuro.config.PotionsConfig>(relaxed = true)

    every { mockPlugin.server } returns mockServer
    every { mockServer.scheduler } returns mockScheduler
    every { mockScheduler.runTaskTimer(any(), any<Runnable>(), any(), any()) } returns mockk(relaxed = true)
    every { mockPlugin.logger } returns mockLogger
    every { mockPlugin.potionsConfig } returns mockPotionsConfig
    every { mockPotionsConfig.splashFallbackRadius } returns 4.0
    every { mockPotionsConfig.splashFallbackRadiusY } returns 2.0

    return PotionListener(mockPlugin)
}
