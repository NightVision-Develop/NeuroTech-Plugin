# ItemsAdder integration

NeuroTech works without ItemsAdder (vanilla materials/model-data). With ItemsAdder 3.6.x it takes the visuals from `itemsadder-id` (`nightvision:<id>`) while name and lore stay in `items.yml`.

The repository ships `itemsadder/contents/nightvision` (configs for armor, melee, ranged, energy blocks, resources and the armor HUD, plus HUD textures). Copy it into `plugins/ItemsAdder/contents/` and run `/iazip`.

## Armor HUD
- HUD id `nightvision:neirovisors`, type `STATUS`, 10 segments (half segments supported).
- Three 18x32 PNGs: `neurovisor_positive`, `neurovisor_half`, `neurovisor_negative` - each is one segment, do not replace them with a full bar.
- `tuning.yml -> hud.armor.segments` must equal the `value.max` of the HUD.

## Reloads
NeuroTech listens to ItemsAdder's load event and re-validates items, recipes and HUDs after every ItemsAdder reload. Details in `itemsadder/README.md`.

> The model/texture assets in `itemsadder/` are intentionally minimal; add your own models under the same namespace.
