package com.nexwave.neuro.manager

import com.nexwave.neuro.NeuroTech
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object EconomyManager {

    private var economy: Economy? = null

    fun init(): Boolean {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            NeuroTech.instance.logger.warning("Vault not found! Economy features disabled.")
            return false
        }

        val rsp = Bukkit.getServicesManager().getRegistration(Economy::class.java)
        if (rsp == null) {
            NeuroTech.instance.logger.warning("No Economy provider found! (Install EssentialsX or similar). Economy features disabled.")
            return false
        }

        economy = rsp.provider
        NeuroTech.instance.logger.info("Vault Economy hooked successfully!")
        return true
    }

    fun isEnabled(): Boolean = economy != null

    fun getBalance(player: Player): Double {
        return economy?.getBalance(player) ?: 0.0
    }

    fun deposit(player: Player, amount: Double) {
        economy?.depositPlayer(player, amount)
    }

    fun withdraw(player: Player, amount: Double) {
        economy?.withdrawPlayer(player, amount)
    }
}