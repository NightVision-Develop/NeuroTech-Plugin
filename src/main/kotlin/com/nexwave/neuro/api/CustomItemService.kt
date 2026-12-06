package com.nexwave.neuro.api

import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.tech.TechBlockRecord
import com.nexwave.neuro.tech.TechItemService
import org.bukkit.Location
import org.bukkit.block.ShulkerBox
import org.bukkit.block.TileState
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

object CustomItemService {

    /**
     * Карта соответствия ID блока к его PDC-ключу для PvP-блоков.
     */
    private val pvpBlocks = mapOf(
        "gravi_funnel" to Keys.GRAVI_FUNNEL_BLOCK_ID
    )

    /**
     * Проверяет, является ли блок размещённым уникальным блоком.
     */
    fun isUniqueBlock(location: Location): Boolean {
        return getUniqueBlockItem(location) != null
    }

    /**
     * Возвращает предмет размещённого unique block.
     * Можно использовать перед удалением блока, например после взрыва.
     */
    fun getUniqueBlockItem(location: Location): ItemStack? {
        val block = location.block
        val state = block.state as? TileState

        if (state != null) {
            val container = state.persistentDataContainer
            for ((blockId, pdcKey) in pvpBlocks) {
                if (container.get(pdcKey, PersistentDataType.STRING) != blockId) continue
                val definition = PvpItemsService.getItem(blockId) ?: return null
                return PvpItemsService.createItem(definition, 1)
            }
        }

        val techRecord = TechItemService.getRecord(block) ?: return null
        return createTechBlockItem(techRecord, location)
    }

    /**
     * Дропает предмет размещённого unique block в мир и возвращает его.
     */
    fun dropUniqueBlockItem(location: Location): ItemStack? {
        val item = getUniqueBlockItem(location) ?: return null
        location.world?.dropItemNaturally(location.clone().add(0.5, 0.5, 0.5), item)
        return item
    }

    private fun createTechBlockItem(record: TechBlockRecord, location: Location): ItemStack? {
        return when (record.id) {
            TechItemService.SELECTOR, TechItemService.SELECTOR_FILTER -> {
                val state = location.block.state as? ShulkerBox
                if (state != null) {
                    TechItemService.createSelectorDrop(record.id, state.inventory.contents)
                } else {
                    TechItemService.createTechItem(record.id)
                }
            }

            TechItemService.SPAWNER_UNIQ -> {
                TechItemService.createSpawnerItem(TechItemService.mobFromRecord(record))
            }

            else -> TechItemService.createTechItem(record.id)
        }
    }
}
