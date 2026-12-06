package com.nexwave.neuro.energy

import com.nexwave.neuro.energy.impl.ChaosEnergyBlock
import com.nexwave.neuro.energy.impl.FrostEnergyBlock
import com.nexwave.neuro.energy.impl.RetributionEnergyBlock
import com.nexwave.neuro.energy.impl.SoulEnergyBlock
import com.nexwave.neuro.energy.impl.VoidEnergyBlock

object EnergyBlockRegistry {

    private val blocks = mutableMapOf<String, EnergyBlockHandler>()

    fun register(handler: EnergyBlockHandler) {
        blocks[handler.id.lowercase()] = handler
    }

    fun getHandler(id: String): EnergyBlockHandler? {
        return blocks[id.lowercase()]
    }

    fun init() {
        register(ChaosEnergyBlock("chaos_energyblock"))
        register(SoulEnergyBlock("soul_energyblock"))
        register(FrostEnergyBlock("frost_energyblock"))
        register(VoidEnergyBlock("void_energyblock"))
        register(RetributionEnergyBlock("retribution_energyblock"))
    }
}
