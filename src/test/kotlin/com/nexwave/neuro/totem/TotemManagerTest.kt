package com.nexwave.neuro.totem

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.inventory.EquipmentSlot

/**
 * Проверяет поведение, связанное с `TotemManagerTest`.
 */
class TotemManagerTest : StringSpec({

    "configured passive attributes preserve slot and values" {
        val specs = TotemManager.resolvePassiveAttributeSpecs(
            "totem_reboot_health",
            mapOf(
                "passive-attributes" to listOf(
                    mapOf(
                        "attribute" to "GENERIC_MAX_HEALTH",
                        "amount" to 8.0,
                        "operation" to "ADD_NUMBER",
                        "slot" to "OFFHAND"
                    ),
                    mapOf(
                        "attribute" to "GENERIC_ARMOR",
                        "amount" to -2.0,
                        "operation" to "ADD_NUMBER",
                        "slot" to "MAIN_HAND"
                    )
                )
            )
        )

        specs shouldHaveSize 2
        specs[0].attribute shouldBe Attribute.GENERIC_MAX_HEALTH
        specs[0].amount shouldBe 8.0
        specs[0].operation shouldBe AttributeModifier.Operation.ADD_NUMBER
        specs[0].slot shouldBe EquipmentSlot.OFF_HAND
        specs[1].attribute shouldBe Attribute.GENERIC_ARMOR
        specs[1].amount shouldBe -2.0
        specs[1].slot shouldBe EquipmentSlot.HAND
    }

    "legacy passive keys still resolve when passive-attributes is absent" {
        val specs = TotemManager.resolvePassiveAttributeSpecs(
            "totem_reboot_farm",
            mapOf(
                "speed-penalty" to -0.4,
                "luck-bonus" to 2.0
            )
        )

        specs shouldHaveSize 2
        specs[0].attribute shouldBe Attribute.GENERIC_MOVEMENT_SPEED
        specs[0].amount shouldBe -0.4
        specs[0].operation shouldBe AttributeModifier.Operation.ADD_SCALAR
        specs[0].slot shouldBe null
        specs[1].attribute shouldBe Attribute.GENERIC_LUCK
        specs[1].amount shouldBe 2.0
        specs[1].operation shouldBe AttributeModifier.Operation.ADD_NUMBER
        specs[1].slot shouldBe null
    }

    "slot matcher only allows attributes for the configured hand" {
        TotemManager.slotMatches(EquipmentSlot.OFF_HAND, EquipmentSlot.OFF_HAND) shouldBe true
        TotemManager.slotMatches(EquipmentSlot.OFF_HAND, EquipmentSlot.HAND) shouldBe false
        TotemManager.slotMatches(null, EquipmentSlot.HAND) shouldBe true
    }
})
