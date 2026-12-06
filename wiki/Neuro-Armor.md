# Neuro-armor

![neuroarmor](../assets/gallery/03-neuroarmor.png)

A **NeuroVisor** worn in the helmet slot activates a *virtual* armor set: the chestplate / leggings / boots entries (`*_chestplate`, `*_leggings`, `*_boots`) are "virtual parts" that exist so the set has stats and durability without occupying real slots.

| Set | Active (triple Shift) | Passive |
|---|---|---|
| **ADAPTIVE** | environment-based: water breathing, lava fire-resistance, night vision below Y60, +15% damage resistance in combat | +4 toughness |
| **SPEED** | dash forward (max 2 dashes, 25s) | +15% move & attack speed, -10% damage taken |
| **POWERFUL** | x1.4 damage for 8s (45s) | +15% attack, +10% damage taken |
| **DEFEND** | immunity to ranged attacks 10s (40s) | +15% protection, -10% attack speed |
| **HEALTH** | at 50% HP: Regeneration II 10s + 2 heals (80s) | +3 hearts, -15% move speed |

Also in `armor/impl/`: **Scarlet** (diamond set, full-set Strength I / Speed I / Resistance I, cannot be upgraded to netherite) and **Carbon** (netherite-style set).

## Durability HUD
`VirtualArmorDurability` tracks wear (default `armor.virtual-durability-default: 2000`). With ItemsAdder, `ArmorDurabilityHud` shows a 10-segment bar (half segments supported) - see [ItemsAdder](ItemsAdder-Integration.md). NeuroVisors cannot be equipped over real armor in the same slot (guarded in `ArmorListener`).
