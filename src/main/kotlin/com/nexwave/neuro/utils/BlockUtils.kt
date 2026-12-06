package com.nexwave.neuro.utils

import com.nexwave.neuro.NeuroTech
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.util.Vector

object BlockUtils {

    /**
     * Создает визуальный эффект подпрыгивающих блоков без сохранения их на земле.
     * Оптимизировано для предотвращения лагов при массовом использовании.
     */
    fun createPoppingBlocks(center: Location, radius: Double) {
        val world = center.world ?: return
        val radiusInt = radius.toInt()

        var spawnedCount = 0
        val maxBlocks = 12 // Жесткое ограничение количества блоков на удар (защита от лагов)

        for (x in -radiusInt..radiusInt) {
            for (z in -radiusInt..radiusInt) {
                if (spawnedCount >= maxBlocks) break
                if (x * x + z * z > radius * radius) continue

                // Спавним блоки только с определенной вероятностью (~15%)
                if (Math.random() > 0.15) continue

                val blockLoc = center.clone().add(x.toDouble(), -1.0, z.toDouble())
                val block = blockLoc.block

                if (block.isEmpty || block.isLiquid) continue

                val fallingBlock = world.spawnFallingBlock(
                    blockLoc.clone().add(0.5, 1.0, 0.5),
                    block.blockData
                )

                fallingBlock.dropItem = false

                val randomY = 0.25 + Math.random() * 0.25
                fallingBlock.velocity = Vector(0.0, randomY, 0.0)

                // Удаляем блок через 8 тиков (~0.4 сек), пока он в воздухе, чтобы он не затвердевал
                Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
                    if (fallingBlock.isValid) {
                        fallingBlock.remove()
                    }
                }, 8L)

                spawnedCount++
            }
        }
    }
}
