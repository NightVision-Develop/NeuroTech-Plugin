<p align="center"><img src="assets/modrinth/logo.png" width="160" alt="NeuroTech logo"></p>

# NeuroTech

Cyberpunk gear for Paper survival / PvP servers: **neuro-armor, ability weapons, special arrows, combat potions, 43 custom enchantments, energy blocks, totems and tech machines** - all driven by YAML.

![overview](assets/gallery/01-overview.png)

> Server: **Paper 1.16.5** (api-version 1.16) | Java **17** | Language: Kotlin
> Optional integrations: **ItemsAdder**, **WorldGuard**, **Vault**, **NightBosses**, **PvpMode** (via the `pvp-mode-api` service interface)
> The bundled item names, lore and messages are **Russian**; everything is editable in the configs.

## Highlights

| | |
|---|---|
| **82 items** | weapons, neuro-armor sets, totems, energy blocks, furnaces, tools, spawner pickaxes... |
| **43 enchantments** | custom enchant books, max 3 per item, WorldGuard-aware |
| **11 arrows / 20 potions / 8 PvP items** | each with its own effect and cooldown |
| **Cooldown + armor HUD** | action-bar cooldowns and a segmented durability HUD (ItemsAdder) |
| **Hot reload** | `/neuro reload`; missing config keys are added automatically |

See the **[Wiki](wiki/Home.md)** for every item and mechanic.

## Install

1. Put `NeuroTech-<version>.jar` into `plugins/` of a Paper 1.16.5 server running Java 17.
2. (Recommended) install **ItemsAdder** and copy `itemsadder/contents/nightvision` into `plugins/ItemsAdder/contents/`, run `/iazip`.
3. Start the server, then edit `plugins/NeuroTech/*.yml` and run `/neuro reload`.

Details: [Installation](wiki/Installation.md).

## Build

```powershell
./gradlew shadowJar
```

The jar appears in `build/libs/`. Requires **JDK 17** (Gradle 8.8 cannot run on JDK 23+). No proprietary jars are needed to compile.

## Documentation

[Home](wiki/Home.md) | [Installation](wiki/Installation.md) | [Commands & permissions](wiki/Commands-and-Permissions.md) | [Weapons](wiki/Weapons.md) | [Neuro-armor](wiki/Neuro-Armor.md) | [Arrows](wiki/Arrows.md) | [Potions](wiki/Potions.md) | [Enchantments](wiki/Enchantments.md) | [Off-hand & utility](wiki/Off-hand-and-Utility.md) | [Configuration](wiki/Configuration.md) | [ItemsAdder](wiki/ItemsAdder-Integration.md) | [Architecture](wiki/Architecture.md) | [Developer API](wiki/Developer-API.md) | [FAQ](wiki/FAQ.md)

## License

[MIT](LICENSE)

## Author

Made by **NightWise**. Issues and pull requests are welcome.

