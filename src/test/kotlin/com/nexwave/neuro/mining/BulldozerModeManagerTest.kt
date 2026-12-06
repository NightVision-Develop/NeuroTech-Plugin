package com.nexwave.neuro.mining

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class BulldozerModeManagerTest : StringSpec({

    "stored bulldozer state overrides the configured default" {
        BulldozerModeManager.resolveEnabled(1.toByte(), defaultEnabled = false) shouldBe true
        BulldozerModeManager.resolveEnabled(0.toByte(), defaultEnabled = true) shouldBe false
    }

    "missing bulldozer state follows the configured default" {
        BulldozerModeManager.resolveEnabled(null, defaultEnabled = true) shouldBe true
        BulldozerModeManager.resolveEnabled(null, defaultEnabled = false) shouldBe false
    }

    "bulldozer state is encoded as a persistent byte" {
        BulldozerModeManager.encodeEnabled(true) shouldBe 1.toByte()
        BulldozerModeManager.encodeEnabled(false) shouldBe 0.toByte()
    }
})
