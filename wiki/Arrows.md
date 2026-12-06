# Arrows

![arrows](../assets/gallery/04-arrows.png)

Arrows are data (`arrows.yml`) plus effect classes in `arrows/effects/`, run by `ArrowEngine`. Give one with `/neuro arrow <player> <id>`.

| ID | Effect |
|---|---|
| `arrow_freeze` | fully freezes the target for 5s |
| `arrow_discharge` | chance to summon lightning; Slowness on landing / on hit |
| `arrow_teleport` | teleports you to the landing point; swaps places with a hit player |
| `arrow_clear` | removes all negative effects |
| `arrow_tnt` | explodes 3s after landing |
| `arrow_dmg` | 50% chance of double damage |
| `arrow_fly` | Levitation V, Slow Falling, Blindness |
| `arrow_heal` | Instant Health III + Regeneration II, but stun, blindness and Weakness |
| `arrow_momentalka` | Instant Damage III |
| `arrow_nausea` | Hunger, Poison, Nausea |
| `arrow_protocolka` | Mining Fatigue V, Wither II, Slowness X, Blindness |

## Boss guard

`BossGuardService` prevents arrow effects on bosses. A target counts as a boss when its entity type is in `boss-guard.types` (default `ENDER_DRAGON`, `WITHER`, `ELDER_GUARDIAN`) or it carries a scoreboard tag from `boss-guard.tags` / `boss-guard.tag-prefixes` (default `boss`, `boss:*`, `boss_*`). Use `boss-guard.enabled: false` to turn the guard off, or `fallback-enabled: false` to skip the type/tag checks.
