# Developer API

## NeuroAbilityUseEvent
Fired by NeuroTech when an ability or custom item is used (not cancellable - treat it as a notification).

```kotlin
class NeuroAbilityUseEvent(
    val player: Player,
    val itemId: String,       // config id, e.g. "sinhro_katana", "enchant_hook"
    val item: ItemStack?,     // may be null (e.g. projectile hit)
    val abilityType: String,  // "right_click", "hit", "passive", "armor_sneak", "enchant_proc", ...
    val target: Entity? = null
) : Event()
```

```kotlin
@EventHandler
fun onAbility(e: NeuroAbilityUseEvent) {
    logger.info("${e.player.name} used ${e.itemId} (${e.abilityType})")
}
```

## CustomItemService
`CustomItemService.isUniqueBlock(location)` / `getUniqueBlockItem(location)` let other plugins (e.g. explosion handlers) recognise placed unique blocks and return their item.

## PvP provider
Implement `com.nexwave.pvpMode.api.PvpModeService` (module `pvp-mode-api`) and register it in the Bukkit `ServicesManager`, then set `pvp.provider: pvpmode` in `combat.yml`.
