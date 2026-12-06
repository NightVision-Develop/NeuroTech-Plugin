package com.nexwave.pvpMode.api;

import org.bukkit.entity.Player;

public interface PvpModeService {
    boolean isInFight(Player player);

    void startFight(Player player, int seconds);

    void startInfinityFight(Player player);

    void stopFight(Player player);
}
