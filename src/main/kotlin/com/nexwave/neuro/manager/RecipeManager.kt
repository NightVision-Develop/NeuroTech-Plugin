package com.nexwave.neuro.manager

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.PrepareItemCraftEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.Recipe
import org.bukkit.inventory.RecipeChoice
import org.bukkit.inventory.ShapedRecipe
import org.bukkit.inventory.ShapelessRecipe
import org.bukkit.Keyed

/**
 * Координирует состояние и операции, связанные с модулем внутренних менеджеров.
 */
object RecipeManager : Listener {

    private val managedRecipeKeys = mutableSetOf<NamespacedKey>()
    private val managedRecipes = mutableMapOf<NamespacedKey, ManagedRecipe>()

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun clearRecipes() {
        clearManagedRecipes()
    }

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    fun loadRecipes(config: ConfigurationSection) {
        clearManagedRecipes()

        for (key in config.getKeys(false)) {
            val section = config.getConfigurationSection(key) ?: continue
            val type = section.getString("type", "SHAPED")
            val amount = section.getInt("result-amount", 1)

            val resultItem = getItem(key, amount)
            if (resultItem == null) {
                NeuroTech.instance.logger.warning("Recipe result '$key' not found!")
                continue
            }

            val recipeKey = NamespacedKey(NeuroTech.instance, key)
            Bukkit.removeRecipe(recipeKey)

            try {
                if (type == "SHAPED") {
                    val recipe = ShapedRecipe(recipeKey, resultItem)
                    val shape = section.getStringList("shape")
                    recipe.shape(*shape.toTypedArray())

                    val ingredients = section.getConfigurationSection("ingredients")
                    if (ingredients != null) {
                        for (charKey in ingredients.getKeys(false)) {
                            val matName = ingredients.getString(charKey) ?: continue
                            val ingredient = getRecipeChoice(matName)
                            if (ingredient != null) {
                                recipe.setIngredient(charKey[0], ingredient)
                            }
                        }
                    }
                    if (Bukkit.addRecipe(recipe)) {
                        managedRecipeKeys += recipeKey
                        rememberRecipe(recipeKey, type, section)
                    }
                } else if (type == "SHAPELESS") {
                    val recipe = ShapelessRecipe(recipeKey, resultItem)
                    val ingredients = section.getStringList("ingredients")
                    for (matName in ingredients) {
                        val ingredient = getRecipeChoice(matName)
                        if (ingredient != null) {
                            recipe.addIngredient(ingredient)
                        }
                    }
                    if (Bukkit.addRecipe(recipe)) {
                        managedRecipeKeys += recipeKey
                        rememberRecipe(recipeKey, type, section)
                    }
                }
            } catch (e: Exception) {
                NeuroTech.instance.logger.warning("Failed to load recipe for $key: ${e.message}")
            }
        }
        NeuroTech.instance.logger.info("Recipes loaded!")
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun clearManagedRecipes() {
        for (key in managedRecipeKeys) {
            Bukkit.removeRecipe(key)
        }
        managedRecipeKeys.clear()
        managedRecipes.clear()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getItem(name: String, amount: Int): ItemStack? {
        val custom = ItemManager.getItemById(name)
        if (custom != null) {
            val item = ItemManager.createItemStack(custom)

            item.amount = if (ItemManager.isStackable(custom)) amount.coerceAtLeast(1) else 1
            return item
        }
        val material = Material.getMaterial(name.uppercase())
        if (material != null) {
            return ItemStack(material, amount)
        }
        return null
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getRecipeChoice(name: String): RecipeChoice? {
        val custom = ItemManager.getItemById(name)
        if (custom != null) {
            return RecipeChoice.MaterialChoice(ItemManager.createItemStack(custom).type)
        }
        val material = Material.getMaterial(name.uppercase())
        if (material != null) {
            return RecipeChoice.MaterialChoice(material)
        }
        return null
    }

    private fun rememberRecipe(
        recipeKey: NamespacedKey,
        type: String?,
        section: ConfigurationSection
    ) {
        val normalizedType = type?.uppercase() ?: "SHAPED"
        val customIngredients = mutableMapOf<Char, String>()
        val shapelessCustomIngredients = mutableListOf<String>()

        if (normalizedType == "SHAPED") {
            val ingredients = section.getConfigurationSection("ingredients") ?: return
            for (charKey in ingredients.getKeys(false)) {
                val ingredientId = ingredients.getString(charKey) ?: continue
                if (ItemManager.getItemById(ingredientId) != null) {
                    customIngredients[charKey[0]] = ingredientId
                }
            }
        } else {
            for (ingredientId in section.getStringList("ingredients")) {
                if (ItemManager.getItemById(ingredientId) != null) {
                    shapelessCustomIngredients += ingredientId
                }
            }
        }

        if (customIngredients.isEmpty() && shapelessCustomIngredients.isEmpty()) return

        managedRecipes[recipeKey] =
            ManagedRecipe(
                type = normalizedType,
                shape = section.getStringList("shape"),
                shapedCustomIngredients = customIngredients,
                shapelessCustomIngredients = shapelessCustomIngredients
            )
    }

    @EventHandler
    fun onPrepareItemCraft(event: PrepareItemCraftEvent) {
        val key = getRecipeKey(event.recipe) ?: return
        val managed = managedRecipes[key] ?: return
        if (matchesManagedRecipe(event.inventory.matrix, managed)) return
        event.inventory.result = null
    }

    private fun getRecipeKey(recipe: Recipe?): NamespacedKey? {
        return (recipe as? Keyed)?.key
    }

    private fun matchesManagedRecipe(matrix: Array<out ItemStack>, recipe: ManagedRecipe): Boolean {
        return if (recipe.type == "SHAPED") {
            matchesShapedRecipe(matrix, recipe)
        } else {
            matchesShapelessRecipe(matrix, recipe)
        }
    }

    private fun matchesShapedRecipe(matrix: Array<out ItemStack>, recipe: ManagedRecipe): Boolean {
        for (row in recipe.shape.indices) {
            val line = recipe.shape[row]
            for (column in line.indices) {
                val expectedId = recipe.shapedCustomIngredients[line[column]] ?: continue
                val index = row * 3 + column
                val item = matrix.getOrNull(index)
                if (!ItemManager.matchesDefinition(item, expectedId)) return false
            }
        }
        return true
    }

    private fun matchesShapelessRecipe(matrix: Array<out ItemStack>, recipe: ManagedRecipe): Boolean {
        val remaining = recipe.shapelessCustomIngredients.groupingBy { it }.eachCount().toMutableMap()
        for (item in matrix) {
            val itemId = ItemManager.getItemId(item) ?: continue
            val count = remaining[itemId] ?: continue
            if (count <= 1) {
                remaining.remove(itemId)
            } else {
                remaining[itemId] = count - 1
            }
        }
        return remaining.isEmpty()
    }

    private data class ManagedRecipe(
        val type: String,
        val shape: List<String>,
        val shapedCustomIngredients: Map<Char, String>,
        val shapelessCustomIngredients: List<String>
    )
}
