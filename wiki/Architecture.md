# Architecture

![architecture](images/architecture.png)

- `NeuroTech.kt` - `onEnable`: init configs -> load items -> registries -> listeners -> scheduler tasks. `/neuro reload` stops tasks, reloads configs and content, restarts tasks.
- `config/` - one class per YAML file on top of `BaseConfiguration` (path-annotated values, auto-merge of new keys).
- `items/` - `ItemManager` builds ItemStacks (ItemsAdder or vanilla), `ItemTextComponents` renders MiniMessage text with Adventure, `UniqueItemRegionGuard` blocks unique items in regions.
- `weapon/`, `armor/`, `energy/`, `totem/`, `tech/` - handler + registry pattern: a handler per item id, a registry that maps ids to handlers, a listener that forwards Bukkit events, and a periodic task for passive effects.
- `arrows/`, `potions/`, `pvp/` - engine + effect/handler classes, service objects holding loaded definitions.
- `enchantments/` - manager + several listeners grouped by trigger (combat, mining, passive, retention).
- `combat/` - weapon/armor swap policy and PvP-state provider (PvpMode service, metadata or scoreboard tag).
- `hud/`, `utils/CooldownHud` - action-bar and ItemsAdder HUDs.
- `api/` - public API for other plugins.
- `pvp-mode-api/` - tiny Gradle module with the `PvpModeService` interface that a PvP plugin registers in the Bukkit ServicesManager.

![ability flow](images/ability-flow.png)
