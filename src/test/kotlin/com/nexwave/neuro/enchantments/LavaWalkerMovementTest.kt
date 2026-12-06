package com.nexwave.neuro.enchantments

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.mockk.every
import io.mockk.mockk
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.util.Vector

class LavaWalkerMovementTest : StringSpec({
    "walking predicts lava even when Bukkit velocity is zero" {
        val world = mockk<World>()
        val lava = mockk<Block>()
        val air = mockk<Block>()
        every { lava.type } returns Material.LAVA
        every { air.type } returns Material.AIR
        every { world.getBlockAt(any(), any(), any()) } answers {
            if (firstArg<Int>() == 1 && secondArg<Int>() == 64 && thirdArg<Int>() == 0) lava else air
        }

        val blocks = EnchantmentListener().lavaWalkerSurfaceBlocks(
            Location(world, 0.5, 65.0, 0.5),
            Location(world, 0.6, 65.0, 0.5),
            Vector(0.0, 0.0, 0.0)
        )

        blocks shouldContain lava
    }

    "high fall reaches lava surface before the next move" {
        val world = mockk<World>()
        val lava = mockk<Block>()
        val air = mockk<Block>()
        every { lava.type } returns Material.LAVA
        every { air.type } returns Material.AIR
        every { world.getBlockAt(any(), any(), any()) } answers {
            if (firstArg<Int>() == 0 && secondArg<Int>() == 64 && thirdArg<Int>() == 0) lava else air
        }

        val blocks = EnchantmentListener().lavaWalkerSurfaceBlocks(
            Location(world, 0.5, 70.0, 0.5),
            Location(world, 0.5, 67.0, 0.5),
            Vector(0.0, -3.5, 0.0)
        )

        blocks shouldContain lava
    }

    "running jump reaches lava beyond the current footprint" {
        val world = mockk<World>()
        val lava = mockk<Block>()
        val air = mockk<Block>()
        every { lava.type } returns Material.LAVA
        every { air.type } returns Material.AIR
        every { world.getBlockAt(any(), any(), any()) } answers {
            if (firstArg<Int>() == 2 && secondArg<Int>() == 64 && thirdArg<Int>() == 0) lava else air
        }

        val blocks = EnchantmentListener().lavaWalkerSurfaceBlocks(
            Location(world, 0.5, 66.0, 0.5),
            Location(world, 1.5, 65.0, 0.5),
            Vector(1.4, -0.5, 0.0)
        )

        blocks shouldContain lava
    }
})
