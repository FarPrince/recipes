package com.flauschcode.broccoli.recipe.sections

import com.flauschcode.broccoli.recipe.directions.DirectionBuilder
import com.flauschcode.broccoli.recipe.ingredients.IngredientBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeSectionsTest {

    private val ingredients = "100 g sugar\n# Dough:\n500 g flour\n- 1 1/2 cups (360 ml) water\n\n## Topping\n2 tbsp oil"

    @Test
    fun headers() {
        assertEquals("Dough", RecipeSections.headerTitle("# Dough:"))
        assertEquals("Sauce", RecipeSections.headerTitle("  ### Sauce  "))
        assertNull(RecipeSections.headerTitle("#hashtag"))
        assertNull(RecipeSections.headerTitle("#### too deep"))
        assertNull(RecipeSections.headerTitle("# "))
        assertEquals("# Dough", RecipeSections.header(" Dough: "))
    }

    @Test
    fun ingredient_sections() {
        val sections = RecipeSections.ingredientSections(ingredients)
        assertEquals(listOf(null, "Dough", "Topping"), sections.map { it.title })
        assertEquals(listOf("1 1/2", "500"), sections[1].items.map { it.quantity }.reversed())
        assertEquals(" cups (360 ml) water", sections[1].items[1].text)
    }

    @Test
    fun legacy_builders_skip_headers() {
        assertEquals(4, IngredientBuilder.from(ingredients).size)
        val directions = DirectionBuilder.from("# Prep\n1. Chop\n# Cook\nFry\nServe")
        assertEquals(listOf(1, 2, 3), directions.map { it.position })
    }

    @Test
    fun steps_are_numbered_across_sections() {
        val lines = RecipeSections.directionLines("# Prep\n1. Chop\n# Cook\nFry\n\nServe")
        val steps = lines.filterIsInstance<RecipeLine.Step>()
        assertEquals(listOf(1, 2, 3), steps.map { it.direction.position })
        assertEquals(listOf("Prep", "Cook", "Cook"), steps.map { it.section })
        assertEquals("Chop", steps[0].direction.text)
    }

    @Test
    fun quantity_with_regex_characters_is_removed_literally() {
        // Used to be passed to replaceFirst as a regex: "1.5" also matched "1x5".
        val i = IngredientBuilder.parse("1.5 l (1x5) water")!!
        assertEquals("1.5", i.quantity)
        assertEquals(" l (1x5) water", i.text)
    }
}
