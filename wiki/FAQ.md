# FAQ

**Items look like plain vanilla ones.** ItemsAdder is missing or its data is not loaded yet; NeuroTech waits for it and logs `ItemsAdder initialized`. Set `integrations.itemsadder-items: false` to use vanilla visuals on purpose.

**The plugin does not start / `NoClassDefFoundError: kotlin/...`.** The server could not download libraries from Maven Central. Check connectivity, or install the MCKotlinPaper plugin.

**PvP checks do nothing.** `pvp.provider` is `pvpmode` but no `PvpModeService` is registered. Use `metadata` or `scoreboard-tag`, or `stub`.

**Armor HUD does not show.** Check `tuning.yml -> hud.armor`, that the ItemsAdder HUD `nightvision:neirovisors` exists and the resource pack is applied.

**Texts are Russian.** Edit `items.yml`, `messages.yml`, `ru.yml`, `custom_enchants.yml` - no rebuild needed, just `/neuro reload` and re-give the items.

**Is it safe to enable scripts?** Only on servers where every config editor is trusted - scripts are arbitrary JavaScript.
