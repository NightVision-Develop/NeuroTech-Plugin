package com.nexwave.neuro.potions.api

import org.bukkit.Location
import org.bukkit.entity.LivingEntity

/**
 * Описывает контракт обработчика нейро-зелья.
 */
interface PotionHandler {
    val type: NeuroPotionType

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    fun onConsume(ctx: PotionContext) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    fun onSplashHit(ctx: PotionContext, affected: Collection<LivingEntity>, location: Location) {}
}
