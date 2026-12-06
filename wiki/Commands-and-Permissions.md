# Commands & permissions

Alias for `/neuro`: `/nt`.

| Command | Description |
|---|---|
| `/neuro reload` | reload all configs and content |
| `/neuro item <player> <id> [amount]` | give a custom item |
| `/neuro enchant <player> <id> <level> [amount]` | give an enchantment book |
| `/neuro arrow <player> <id> [amount]` | give a special arrow |
| `/neuro projectile <player> <id> [amount]` | give a projectile |
| `/neuro potion <player> <id> [amount]` | give a potion |
| `/neuro pvpitem <player> <id> [amount]` | give a PvP item |
| `/neuro item_all` | chest with every item |
| `/neuro modeldata` | show the model-data of the held item |
| `/neuro pvpdebug [player]` | PvP-state debugging |
| `/giveneuroitem`, `/giveneuroarrow`, `/giveneuroprojectile`, `/giveneuropotion` `<player> <id> [amount]` | standalone give commands |

## Permissions
| Node | Default | Meaning |
|---|---|---|
| `neuro.admin` | op | admin / give commands |
| `neuro.shulker.open` | false | declared in `plugin.yml` |
| value of `permissions.shulker-open` in `config.yml` (default `neuro.shulker.open_pkm`) | - | open portable shulkers from the hand with RMB |
