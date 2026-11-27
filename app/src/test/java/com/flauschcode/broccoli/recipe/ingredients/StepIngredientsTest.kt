package com.flauschcode.broccoli.recipe.ingredients

import com.flauschcode.broccoli.recipe.sections.RecipeSections
import org.junit.Assert.assertEquals
import org.junit.Test

class StepIngredientsTest {

    private fun used(step: String, ingredients: String, section: String? = null): List<String> =
        StepIngredients.find(step, RecipeSections.ingredientSections(ingredients), section).map { it.ingredient.text.trim() }

    @Test
    fun strips_amounts_units_and_notes_from_names() {
        assertEquals(listOf(listOf("flour")), StepIngredients.names(" cups (240 g) flour, sifted"))
        assertEquals(listOf(listOf("garlic")), StepIngredients.names(" cloves garlic, minced"))
        assertEquals(listOf(listOf("large", "onion")), StepIngredients.names(" large onion chopped"))
        assertEquals(listOf(listOf("salt"), listOf("black", "pepper")), StepIngredients.names("salt and black pepper to taste"))
        assertEquals(listOf(listOf("clove")), StepIngredients.names(" cloves"))
        assertEquals(emptyList<List<String>>(), StepIngredients.names(" cups"))
    }

    @Test
    fun matches_whole_words_only() {
        assertEquals(emptyList<String>(), used("Bring the water to a boil.", "2 tbsp oil"))
        assertEquals(emptyList<String>(), used("Peel the apples.", "1 ice cube"))
        assertEquals(listOf("tbsp oil"), used("Heat the oil.", "2 tbsp oil"))
    }

    @Test
    fun ignores_case_and_simple_plurals() {
        assertEquals(listOf("eggs"), used("Beat the egg until frothy.", "3 eggs"))
        assertEquals(listOf("egg"), used("Add the EGGS one at a time.", "1 egg"))
        assertEquals(listOf("tomato"), used("Halve the tomatoes.", "4 tomato"))
        assertEquals(listOf("cup berries"), used("Scatter a berry on each.", "1 cup berries"))
        assertEquals(listOf("g cookies"), used("Crush the cookie.", "200 g cookies"))
        assertEquals(emptyList<String>(), used("Leave for 5 minutes.", "2 curry leaves"))
        assertEquals(listOf("bay leaf"), used("Add the bay leaves.", "1 bay leaf"))
    }

    @Test
    fun matches_by_the_end_of_a_long_name() {
        assertEquals(listOf("tbsp extra virgin olive oil"), used("Warm the olive oil in a pan.", "2 tbsp extra virgin olive oil"))
        assertEquals(listOf("g all-purpose flour"), used("Sift the flour.", "250 g all-purpose flour"))
    }

    @Test
    fun slashes_name_either_word_or_the_whole() {
        val list = "1 aubergine/eggplant\n2 green chili\n2 tsp chili/sambar powder"
        assertEquals(listOf("aubergine/eggplant"), used("Cube the aubergine.", list))
        assertEquals(listOf("aubergine/eggplant"), used("Salt the eggplant.", list))
        assertEquals(listOf("tsp chili/sambar powder"), used("Add tumeric and chili/sambar powder.", list))
    }

    @Test
    fun the_longer_match_wins() {
        val list = "2 tbsp olive oil\n1 tsp sesame oil"
        assertEquals(listOf("tbsp olive oil"), used("Heat the olive oil.", list))
        assertEquals(listOf("tbsp olive oil", "tsp sesame oil"), used("Heat the oil.", list))
        assertEquals(listOf("tbsp olive oil", "tsp sesame oil"), used("Fry in olive oil, then add the sesame oil.", list))
    }

    @Test
    fun finds_several_in_recipe_order_and_skips_headers() {
        val list = "# Dough:\n500 g flour\n1 tsp salt\n# Topping\n2 onions, sliced\nsalt and pepper"
        assertEquals(listOf("g flour", "tsp salt"), used("Mix the flour with the salt.", list).take(2))
        assertEquals(listOf("onions, sliced", "salt and pepper"), used("Fry the onion with pepper.", list))
        assertEquals(emptyList<String>(), used("Dough", list))
        assertEquals(emptyList<String>(), used("Let it rest for an hour.", list))
    }

    @Test
    fun prefers_the_steps_own_section_for_a_shared_name() {
        val list = "# Dough\n100 g butter\n# Topping\n50 g butter"
        assertEquals(listOf("g butter"), used("Rub in the butter.", list, "Topping").also {
            assertEquals(1, it.size)
        })
        assertEquals(1, StepIngredients.find("Rub in the butter.", RecipeSections.ingredientSections(list), "Topping").single().section)
        assertEquals(2, used("Rub in the butter.", list).size)
        assertEquals(2, used("Rub in the butter.", list, "Baking").size)
    }
}
