# Installation

## Requirements
- **Paper 1.16.5** (the plugin declares `api-version: 1.16`)
- **Java 17** on the server (the plugin is compiled with a JDK 17 toolchain)
- Optional (all `softdepend`): **ItemsAdder** (models + armor HUD), **WorldGuard** (region protection), **Vault** (economy), **NightBosses** (boss detection for arrows)

The Kotlin runtime and Nashorn are downloaded by Paper from the `libraries:` list in `plugin.yml` on first start, so the server needs internet access once.

## Steps
1. Drop the jar into `plugins/` and start the server once - the configs are generated in `plugins/NeuroTech/`.
2. With ItemsAdder: copy `itemsadder/contents/nightvision` from this repository into `plugins/ItemsAdder/contents/`, run `/iazip` and let players accept the resource pack. See [ItemsAdder](ItemsAdder-Integration.md).
3. Without ItemsAdder: set `integrations.itemsadder-items: false` in `config.yml`; items fall back to the vanilla `material` / model-data from `items.yml`.
4. Give yourself items: `/neuro item <player> <id>`.

## Updating
Replace the jar and run `/neuro reload`. Missing keys are appended to your existing YAML files automatically; your edits are kept.
