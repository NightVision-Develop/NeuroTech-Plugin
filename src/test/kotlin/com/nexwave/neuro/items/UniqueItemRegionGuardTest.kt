package com.nexwave.neuro.items

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder

class UniqueItemRegionGuardTest : StringSpec({

    "configured region ids are normalized and deduplicated" {
        UniqueItemRegionGuard.normalizedRegionIds(listOf(" spawn ", "SPAWN", "market", ""))
            .shouldContainExactlyInAnyOrder("spawn", "market")
    }

    "an active region matches the configured list case-insensitively" {
        UniqueItemRegionGuard.intersectsBlockedRegions(
            activeRegionIds = setOf("__global__", "Spawn"),
            blockedRegionIds = listOf("spawn")
        ).shouldBeTrue()
    }

    "unlisted regions and an empty configuration do not block use" {
        UniqueItemRegionGuard.intersectsBlockedRegions(setOf("arena"), listOf("spawn"))
            .shouldBeFalse()
        UniqueItemRegionGuard.intersectsBlockedRegions(setOf("spawn"), emptyList())
            .shouldBeFalse()
    }
})
