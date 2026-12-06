package com.nexwave.neuro.weapon

import com.nexwave.neuro.weapon.impl.AstralEdge
import com.nexwave.neuro.weapon.impl.ElectroClaws
import com.nexwave.neuro.weapon.impl.EmBow
import com.nexwave.neuro.weapon.impl.GlitchBlade
import com.nexwave.neuro.weapon.impl.GlitchGun
import com.nexwave.neuro.weapon.impl.GravityGun
import com.nexwave.neuro.weapon.impl.PulseRifle
import com.nexwave.neuro.weapon.impl.Resonator
import com.nexwave.neuro.weapon.impl.SynchroKatana
import com.nexwave.neuro.weapon.impl.TeslaCrossbow

object WeaponRegistry {

    private val weapons = mutableMapOf<String, WeaponHandler>()

    fun register(handler: WeaponHandler) {
        weapons[handler.id] = handler
    }
    fun getWeapon(id: String) : WeaponHandler? {
        return weapons[id]
    }
    fun init() {
        register(GravityGun("gravity_gun"))
        register(PulseRifle("pulse_rifle"))
        register(EmBow("em_bow"))
        register(TeslaCrossbow("tesla_crossbow"))
        register(GlitchGun("glitch_gun"))
        
        register(GlitchBlade("glitch_blade"))
        register(Resonator("resonator"))
        register(SynchroKatana("sinhro_katana"))
        register(AstralEdge("astral_edge"))
        register(ElectroClaws("electroclaws_predator"))
    }
}