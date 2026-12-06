# NeuroTech

**Cyberpunk gear for Paper survival and PvP servers - neuro-armor, ability weapons, special arrows, combat potions and 43 custom enchantments.**

![NeuroTech](https://raw.githubusercontent.com/NightVision-Develop/NeuroTech-Plugin/master/assets/gallery/01-overview.png)

## What you get

- **10 ability weapons** - Gravity Gun, Pulse Rifle, EM Bow, Tesla Crossbow, Glitch Gun/Blade, Resonator, Synchro Katana, Astral Edge, Electro Claws. Every weapon has an active skill with its own cooldown shown on the action bar.
- **5 NeuroVisor armor sets** - ADAPTIVE, SPEED, POWERFUL, DEFEND, HEALTH. Triple-Shift skills, passive bonuses with real trade-offs and a segmented durability HUD.
- **11 special arrows** - freeze, teleport, detonation, anti-gravity, injection, toxins and more.
- **20 combat potions** - strong buffs that always come with a price.
- **43 custom enchantments** - up to 3 per item, applied with books in the anvil; explosions and block changes respect WorldGuard regions.
- **Energy blocks, Reboot totems, tech furnaces, spawner pickaxes, PvP tools** - 82 custom items in total.
- **Fully configurable** - items, recipes, activation keys, cooldowns, messages. Missing config keys are added automatically, `/neuro reload` applies changes without a restart.

![Weapons](https://raw.githubusercontent.com/NightVision-Develop/NeuroTech-Plugin/master/assets/gallery/02-weapons.png)
![Neuro-armor](https://raw.githubusercontent.com/NightVision-Develop/NeuroTech-Plugin/master/assets/gallery/03-neuroarmor.png)

## Requirements

- **Paper 1.16.5** and **Java 17**
- Internet access on the first start (Paper downloads the Kotlin runtime and Nashorn libraries)
- Optional: **ItemsAdder** (custom models and the armor HUD), **WorldGuard** (region protection), **Vault** (economy)

Without ItemsAdder the plugin works with vanilla materials - set `integrations.itemsadder-items: false` in `config.yml`.

## Quick start

1. Put the jar into `plugins/` and start the server.
2. (Optional) copy `itemsadder/contents/nightvision` from the repository into `plugins/ItemsAdder/contents/` and run `/iazip`.
3. Give yourself an item: `/neuro item <player> <id>`. Browse all of them with `/neuro item_all`.

## Commands

`/neuro reload | item | enchant | arrow | projectile | potion | pvpitem | item_all | modeldata` - alias `/nt`. Permission: `neuro.admin`.

## Good to know

- Default item names, lore and messages are **in Russian**; everything is editable in the YAML files.
- Optional PvP integration: register a `PvpModeService` (module `pvp-mode-api`) or use the metadata / scoreboard-tag provider in `combat.yml`.
- JavaScript scripts (`code.yml`) are **disabled by default**; enable them only on servers where every admin is trusted.

## Links

- **Source & full wiki:** https://github.com/NightVision-Develop/NeuroTech-Plugin
- **Issues / suggestions:** https://github.com/NightVision-Develop/NeuroTech-Plugin/issues
- **License:** MIT

---

## По-русски

**NeuroTech** - плагин для Paper 1.16.5 с киберпанк-снаряжением для выживания и PvP: нейроброня, оружие со способностями, особые стрелы, боевые зелья и 43 кастомных зачарования. Всё настраивается в YAML, перезагрузка командой `/neuro reload`. ItemsAdder, WorldGuard и Vault - опционально. Названия и описания предметов по умолчанию на русском. Подробная документация - в вики на GitHub.
