package com.nexwave.neuro

import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.armor.ArmorListener
import com.nexwave.neuro.armor.ArmorRegistry
import com.nexwave.neuro.armor.ArmorTask
import com.nexwave.neuro.arrows.listeners.ArrowListener
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.arrows.service.BossGuardService
import com.nexwave.neuro.commands.GiveNeuroItemCommand
import com.nexwave.neuro.commands.GiveNeuroItemTabCompleter
import com.nexwave.neuro.commands.GiveNeuroArrowCommand
import com.nexwave.neuro.commands.GiveNeuroArrowTabCompleter
import com.nexwave.neuro.commands.GiveNeuroProjectileCommand
import com.nexwave.neuro.commands.GiveNeuroProjectileTabCompleter
import com.nexwave.neuro.commands.GiveNeuroPotionCommand
import com.nexwave.neuro.commands.GiveNeuroPotionTabCompleter
import com.nexwave.neuro.commands.NeuroCommand
import com.nexwave.neuro.commands.NeuroTabCompleter
import com.nexwave.neuro.config.ArrowsConfig
import com.nexwave.neuro.config.PotionsConfig
import com.nexwave.neuro.config.PvpItemsConfig
import com.nexwave.neuro.potions.listeners.PotionListener
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.potions.state.PotionStateManager
import com.nexwave.neuro.pvp.listeners.PvpItemListener
import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.pvp.state.GraviFunnelManager
import com.nexwave.neuro.combat.CombatListener
import com.nexwave.neuro.combat.PvpStateProvider
import com.nexwave.neuro.combat.SwapPolicyListener
import com.nexwave.neuro.config.CodeConfig
import com.nexwave.neuro.config.CombatConfig
import com.nexwave.neuro.config.CustomEnchantsConfig
import com.nexwave.neuro.config.ItemsConfig
import com.nexwave.neuro.config.MainConfig
import com.nexwave.neuro.config.MessagesConfig
import com.nexwave.neuro.config.ProjectilesConfig
import com.nexwave.neuro.config.RecipesConfig
import com.nexwave.neuro.config.RuConfig
import com.nexwave.neuro.config.SneakConfig
import com.nexwave.neuro.config.TuningConfig
import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigReloadResult
import com.nexwave.neuro.enchantments.EnchantmentListener
import com.nexwave.neuro.enchantments.EnchantBookAnvilListener
import com.nexwave.neuro.enchantments.CombatEnchantListener
import com.nexwave.neuro.enchantments.MiningEnchantListener
import com.nexwave.neuro.enchantments.RegionExplosionListener
import com.nexwave.neuro.enchantments.PassiveEnchantListener
import com.nexwave.neuro.enchantments.RetentionEnchantListener
import com.nexwave.neuro.enchantments.CustomEnchantManager
import com.nexwave.neuro.energy.EnergyBlockListener
import com.nexwave.neuro.energy.EnergyBlockRegistry
import com.nexwave.neuro.hud.ArmorDurabilityHud
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionListener
import com.nexwave.neuro.debug.ItemMetaCorruptionProbe
import com.nexwave.neuro.listeners.BlockListener
import com.nexwave.neuro.listeners.PlayerListener
import com.nexwave.neuro.listeners.ResourceListener
import com.nexwave.neuro.manager.EconomyManager
import com.nexwave.neuro.manager.RecipeManager
import com.nexwave.neuro.manager.ScriptManager
import com.nexwave.neuro.manager.ShockManager
import com.nexwave.neuro.mining.BulldozerModeListener
import com.nexwave.neuro.projectiles.ProjectileManager
import com.nexwave.neuro.special.SpecialItemListener
import com.nexwave.neuro.totem.TotemListener
import com.nexwave.neuro.totem.TotemManager
import com.nexwave.neuro.tech.TechItemListener
import com.nexwave.neuro.tech.TechItemService
import com.nexwave.neuro.weapon.WeaponListener
import com.nexwave.neuro.weapon.WeaponRegistry
import com.nexwave.neuro.weapon.WeaponTask
import com.nexwave.neuro.utils.CooldownHud
import org.bukkit.event.EventHandler
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginEnableEvent
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.scheduler.BukkitTask

/**
 * Содержит логику, связанную с модулем модуля.
 */
class NeuroTech : JavaPlugin() {

    val runtimeConfigs: MutableList<BaseConfiguration> = mutableListOf()
    private var armorTask: BukkitTask? = null
    private var weaponTask: BukkitTask? = null
    private var hudTask: BukkitTask? = null
    private var potionHudTask: BukkitTask? = null
    private var totemTask: BukkitTask? = null
    private var graviTask: BukkitTask? = null
    private var techTask: BukkitTask? = null
    private var itemsAdderCheckTask: BukkitTask? = null
    private var itemsAdderStatusListenerRegistered = false
    private var itemsAdderDataListenerRegistered = false
    lateinit var enchantmentListener: EnchantmentListener
    lateinit var mainConfig: MainConfig
    lateinit var itemsConfig: ItemsConfig
    lateinit var messagesConfig: MessagesConfig
    lateinit var ruConfig: RuConfig
    lateinit var recipesConfig: RecipesConfig
    lateinit var codeConfig: CodeConfig
    lateinit var combatConfig: CombatConfig
    lateinit var customEnchantsConfig: CustomEnchantsConfig
    lateinit var projectilesConfig: ProjectilesConfig
    lateinit var arrowsConfig: ArrowsConfig
    lateinit var potionsConfig: PotionsConfig
    lateinit var pvpItemsConfig: PvpItemsConfig
    lateinit var sneakConfig: SneakConfig
    lateinit var tuningConfig: TuningConfig

    companion object {
        lateinit var instance: NeuroTech
            private set
    }

    /**
     * Инициализирует модуль и подготавливает его к работе.
     */
    override fun onEnable() {
        instance = this
        Keys.init()

        initConfigs()

        val pm = server.pluginManager
        registerItemsAdderListenerIfEnabled()

        reloadRuntimeContent()

        if (server.pluginManager.isPluginEnabled("ItemsAdder")) {
            ItemManager.registerItemsAdderPresentationModifier(this)
        }

        EconomyManager.init()
        WeaponRegistry.init()
        ArmorRegistry.init()
        EnergyBlockRegistry.init()

        // Must be registered before feature listeners so their LOWEST handlers see cancellation.
        pm.registerEvents(UniqueItemRegionListener(), this)
        // TEMP DEBUG: catch PLAYER_HEAD / energyblock name+lore corruption on inventory moves.
        if (ItemMetaCorruptionProbe.ENABLED) {
            pm.registerEvents(ItemMetaCorruptionProbe, this)
            logger.warning("[META-PROBE] temporary item meta corruption logging is ENABLED")
        }
        pm.registerEvents(PlayerListener(), this)
        pm.registerEvents(CombatListener(), this)
        pm.registerEvents(SwapPolicyListener(), this)
        pm.registerEvents(ArrowListener(this), this)
        pm.registerEvents(PotionListener(this), this)
        pm.registerEvents(PotionStateManager, this)
        pm.registerEvents(PvpItemListener(this), this)
        pm.registerEvents(GraviFunnelManager, this)
        pm.registerEvents(WeaponListener(), this)
        pm.registerEvents(ShockManager, this)
        pm.registerEvents(ArmorListener(), this)
        pm.registerEvents(EnergyBlockListener(), this)
        pm.registerEvents(SpecialItemListener(), this)
        pm.registerEvents(TotemListener(), this)
        pm.registerEvents(TechItemListener(), this)
        enchantmentListener = EnchantmentListener()
        pm.registerEvents(enchantmentListener, this)
        pm.registerEvents(EnchantBookAnvilListener(), this)
        pm.registerEvents(CombatEnchantListener(), this)
        pm.registerEvents(MiningEnchantListener(), this)
        pm.registerEvents(RegionExplosionListener(), this)
        pm.registerEvents(BulldozerModeListener(), this)
        pm.registerEvents(PassiveEnchantListener(), this)
        pm.registerEvents(RetentionEnchantListener(), this)
        pm.registerEvents(RecipeManager, this)
        pm.registerEvents(BlockListener(), this)
        pm.registerEvents(ResourceListener(), this)
        startRuntimeTasks()

        getCommand("neuro")?.setExecutor(NeuroCommand())
        getCommand("neuro")?.setTabCompleter(NeuroTabCompleter())
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun initConfigs() {
        runtimeConfigs.clear()
        mainConfig = MainConfig(this)
        itemsConfig = ItemsConfig(this)
        messagesConfig = MessagesConfig(this)
        ruConfig = RuConfig(this)
        recipesConfig = RecipesConfig(this)
        codeConfig = CodeConfig(this)
        combatConfig = CombatConfig(this)
        customEnchantsConfig = CustomEnchantsConfig(this)
        projectilesConfig = ProjectilesConfig(this)
        arrowsConfig = ArrowsConfig(this)
        potionsConfig = PotionsConfig(this)
        pvpItemsConfig = PvpItemsConfig(this)
        sneakConfig = SneakConfig(this)
        tuningConfig = TuningConfig(this)
        runtimeConfigs.add(mainConfig)
        runtimeConfigs.add(itemsConfig)
        runtimeConfigs.add(messagesConfig)
        runtimeConfigs.add(ruConfig)
        runtimeConfigs.add(recipesConfig)
        runtimeConfigs.add(codeConfig)
        runtimeConfigs.add(combatConfig)
        runtimeConfigs.add(customEnchantsConfig)
        runtimeConfigs.add(projectilesConfig)
        runtimeConfigs.add(arrowsConfig)
        runtimeConfigs.add(potionsConfig)
        runtimeConfigs.add(pvpItemsConfig)
        runtimeConfigs.add(sneakConfig)
        runtimeConfigs.add(tuningConfig)
        reloadRuntimeConfigs("Initial config sync")
    }

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reloadRuntimeState() {
        ArmorDurabilityHud.resetForConfigReload()
        stopRuntimeTasks()
        try {
            reloadRuntimeConfigs("Runtime config reload")
            reloadRuntimeContent()
        } finally {
            registerItemsAdderListenerIfEnabled()
            startRuntimeTasks()
        }
    }

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    private fun reloadRuntimeConfigs(reason: String): List<ConfigReloadResult> {
        val results = runtimeConfigs.map { it.reload() }
        logRuntimeConfigSummary(reason, results)
        return results
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun logRuntimeConfigSummary(reason: String, results: List<ConfigReloadResult>) {
        val changedFiles = results.filter(ConfigReloadResult::hasChanges)
        val totalAddedEntries = changedFiles.sumOf(ConfigReloadResult::addedEntriesCount)

        if (changedFiles.isEmpty()) {
            logger.info("[Config] $reason: all ${results.size} runtime config files are up to date.")
            return
        }

        logger.info(
            "[Config] $reason: updated ${changedFiles.size}/${results.size} config files, " +
                "added $totalAddedEntries missing entries."
        )
    }

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reloadRuntimeContent() {
        ItemManager.itemsAdderLoaded = isItemsAdderItemsAvailable()
        if (ItemManager.itemsAdderLoaded) {
            stopItemsAdderCheckTask()
        }
        ScriptManager.reload()
        CustomEnchantManager.reload()
        if (itemsConfig.migrateLegacyItemsAdderIds()) {
            itemsConfig.reload()
        }
        ItemManager.loadItems(itemsConfig.items)
        WeaponRegistry.init()
        ArmorRegistry.init()
        EnergyBlockRegistry.init()
        val recipesSection = recipesConfig.config.getConfigurationSection("recipes")
        if (recipesSection != null) {
            if (!mainConfig.itemsAdderItemsEnabled || ItemManager.itemsAdderLoaded) {
                RecipeManager.loadRecipes(recipesSection)
            } else {
                RecipeManager.clearRecipes()
                logger.info("ItemsAdder data is not loaded yet. Delaying NeuroTech recipe registration.")
            }
        } else {
            logger.warning("Section 'recipes' not found in recipes.yml — no recipes loaded.")
        }
        ProjectileManager.reload()
        ArrowsService.reload()
        BossGuardService.reload()
        PotionsService.reload()
        PvpItemsService.reload()
        TechItemService.reload()
    }

    /**
     * Проверяет, можно ли обращаться к ItemsAdder API для предметов.
     */
    private fun isItemsAdderItemsAvailable(): Boolean {
        if (!mainConfig.itemsAdderItemsEnabled) {
            stopItemsAdderCheckTask()
            return false
        }
        if (!server.pluginManager.isPluginEnabled("ItemsAdder")) {
            stopItemsAdderCheckTask()
            return false
        }

        return runCatching {
            val itemsAdderClass = Class.forName("dev.lone.itemsadder.api.ItemsAdder")
            val areItemsLoaded = itemsAdderClass.getMethod("areItemsLoaded")
            areItemsLoaded.invoke(null) as? Boolean ?: false
        }.getOrElse { error ->
            logger.warning("ItemsAdder item support is enabled, but ItemsAdder API is unavailable: ${error.message}")
            false
        }
    }

    /**
     * Регистрирует обработчик ItemsAdder только при включенной интеграции и установленном плагине.
     */
    private fun registerItemsAdderListenerIfEnabled() {
        val itemIntegrationEnabled = mainConfig.itemsAdderItemsEnabled
        val armorHudEnabled = tuningConfig.armorHudEnabled
        if (!itemIntegrationEnabled && !armorHudEnabled) {
            if (!itemsAdderStatusListenerRegistered) {
                logger.info("ItemsAdder integrations are disabled in NeuroTech configs.")
            }
            return
        }

        if (!itemsAdderStatusListenerRegistered) {
            server.pluginManager.registerEvents(ItemsAdderStatusListener(this), this)
            itemsAdderStatusListenerRegistered = true
        }

        ArmorDurabilityHud.registerItemsAdderReloadListener(this)
        registerItemsAdderDataListener()
        if (itemIntegrationEnabled) {
            scheduleItemsAdderAvailabilityCheck()
        }
    }

    /** Revalidates existing stacks after every ItemsAdder data load/reload. */
    internal fun registerItemsAdderDataListener() {
        if (itemsAdderDataListenerRegistered) return
        if (!server.pluginManager.isPluginEnabled("ItemsAdder")) return

        runCatching {
            val eventClass = Class.forName(
                "dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent"
            ).asSubclass(Event::class.java)
            val listener = object : Listener {}
            val executor = EventExecutor { _, _ ->
                ItemManager.itemsAdderLoaded = false
                stopItemsAdderCheckTask()
                scheduleItemsAdderAvailabilityCheck()
            }
            server.pluginManager.registerEvent(
                eventClass,
                listener,
                EventPriority.MONITOR,
                executor,
                this
            )
            itemsAdderDataListenerRegistered = true
        }.onFailure { error ->
            logger.warning("Cannot register ItemsAdder data reload listener: ${error.message}")
        }
    }

    /**
     * Дожидается загрузки данных ItemsAdder без жесткой runtime-зависимости от его событий.
     */
    fun scheduleItemsAdderAvailabilityCheck() {
        if (!mainConfig.itemsAdderItemsEnabled) {
            stopItemsAdderCheckTask()
            return
        }
        if (!server.pluginManager.isPluginEnabled("ItemsAdder")) {
            logger.info("ItemsAdder is not installed. NeuroTech will use vanilla item definitions.")
            return
        }
        if (ItemManager.itemsAdderLoaded || itemsAdderCheckTask != null) {
            return
        }

        itemsAdderCheckTask = server.scheduler.runTaskTimer(this, Runnable {
            if (!mainConfig.itemsAdderItemsEnabled) {
                stopItemsAdderCheckTask()
                return@Runnable
            }
            if (isItemsAdderItemsAvailable()) {
                logger.info("ItemsAdder initialized. Loading NeuroTech items...")
                ItemManager.itemsAdderLoaded = true
                stopItemsAdderCheckTask()
                reloadRuntimeContent()
            }
        }, 20L, 20L)
    }

    /**
     * Останавливает ожидание готовности ItemsAdder.
     */
    private fun stopItemsAdderCheckTask() {
        itemsAdderCheckTask?.cancel()
        itemsAdderCheckTask = null
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun startRuntimeTasks() {
        stopRuntimeTasks()

        val armorPeriod = tuningConfig.armorTaskPeriodTicks.coerceAtLeast(1).toLong()
        val weaponPeriod = tuningConfig.weaponTaskPeriodTicks.coerceAtLeast(1).toLong()
        val hudPeriod = tuningConfig.hudTaskPeriodTicks.coerceAtLeast(1).toLong()

        armorTask = server.scheduler.runTaskTimer(this, ArmorTask(), armorPeriod, armorPeriod)
        weaponTask = server.scheduler.runTaskTimer(this, WeaponTask(), weaponPeriod, weaponPeriod)
        hudTask = server.scheduler.runTaskTimer(this, Runnable { CooldownHud.tick() }, hudPeriod, hudPeriod)
        potionHudTask = server.scheduler.runTaskTimer(this, Runnable { PotionStateManager.tickHud() }, 200L, 200L)
        totemTask = server.scheduler.runTaskTimer(this, Runnable { TotemManager.tick() }, 20L, 20L)
        graviTask = server.scheduler.runTaskTimer(this, Runnable { GraviFunnelManager.tick() }, 5L, 5L)
        techTask = server.scheduler.runTaskTimer(this, Runnable { TechItemService.tick() }, 1L, 1L)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun stopRuntimeTasks() {
        armorTask?.cancel()
        armorTask = null
        weaponTask?.cancel()
        weaponTask = null
        hudTask?.cancel()
        hudTask = null
        potionHudTask?.cancel()
        potionHudTask = null
        totemTask?.cancel()
        totemTask = null
        graviTask?.cancel()
        graviTask = null
        techTask?.cancel()
        techTask = null
    }

    /**
     * Возвращает менеджер предметов для интеграции.
     */
    fun getItemManager(): Any = ItemManager

    /**
     * Освобождает ресурсы и завершает работу модуля.
     */
    override fun onDisable() {
        ArmorDurabilityHud.hideAll()
        stopRuntimeTasks()
        stopItemsAdderCheckTask()

        for (player in server.onlinePlayers) {
            ArmorRegistry.removeModifiersIfWearing(player)
            TotemManager.removeAllModifiers(player)
        }

        enchantmentListener.revertAllBlocks()
        TechItemService.shutdown()
    }
}

/**
 * Отслеживает появление ItemsAdder и запускает ожидание готовности данных.
 */
private class ItemsAdderStatusListener(private val plugin: NeuroTech) : Listener {

    @EventHandler
    fun onPluginEnable(event: PluginEnableEvent) {
        if (event.plugin.name.equals("ItemsAdder", ignoreCase = true)) {
            ArmorDurabilityHud.registerItemsAdderReloadListener(plugin)
            ArmorDurabilityHud.invalidateAfterItemsAdderReload()
            plugin.registerItemsAdderDataListener()
            plugin.scheduleItemsAdderAvailabilityCheck()
        }
    }
}
