package com.flauschcode.broccoli.recipe.sections

import org.junit.Assert.assertEquals
import org.junit.Test

class LegacySectionDetectorTest {

    @Test
    fun `colon titles become headers`() {
        val text = "For marination:\n2 tbsp yogurt\nSalt to taste\nFor Gravy:\n150g Onion"
        assertEquals("# For marination\n2 tbsp yogurt\nSalt to taste\n# For Gravy\n150g Onion", LegacySectionDetector.ingredients(text))
    }

    @Test
    fun `for lines become headers in ingredients only`() {
        assertEquals("# For the breadsticks\n1 cup warm water", LegacySectionDetector.ingredients("For the breadsticks\n1 cup warm water"))
        assertEquals("For the dough knead well\nRest", LegacySectionDetector.directions("For the dough knead well\nRest"))
    }

    @Test
    fun `block titles after blank lines become headers`() {
        val text = "Baby corn coating\n200 g baby corn\nSalt, as needed\n\nManchurian sauce\n1 tbsp soy sauce\n\nGarnish\n2 tbsp spring onion"
        assertEquals(
            "# Baby corn coating\n200 g baby corn\nSalt, as needed\n\n# Manchurian sauce\n1 tbsp soy sauce\n\n# Garnish\n2 tbsp spring onion",
            LegacySectionDetector.ingredients(text)
        )
        val steps = "Prep\nWash the corn.\n\nFrying\nHeat oil.\n\nServe hot with rice."
        assertEquals("# Prep\nWash the corn.\n\n# Frying\nHeat oil.\n\nServe hot with rice.", LegacySectionDetector.directions(steps))
    }

    @Test
    fun `upper case titles from the old importer become headers`() {
        assertEquals("# DOUGH\nMix flour and water", LegacySectionDetector.directions("DOUGH\nMix flour and water"))
    }

    @Test
    fun `plain lists are left alone`() {
        val ingredients = "Carrots\nOil\nMustard\nSalt"
        assertEquals(ingredients, LegacySectionDetector.ingredients(ingredients))
        val steps = "Heat oil\nShred mango\nAdd coriander"
        assertEquals(steps, LegacySectionDetector.directions(steps))
        val trailing = "Mix well\nFor serving:"
        assertEquals(trailing, LegacySectionDetector.ingredients(trailing))
    }

    @Test
    fun `sentences and numbered steps after blank lines are not headers`() {
        val steps = "Mix.\n\nBefore You Start: rest the batter\nMix again.\n\n1. Bake\n2. Cool"
        assertEquals(steps, LegacySectionDetector.directions(steps))
        val ingredients = "1 cup flour\n\n2 eggs\n1 cup milk"
        assertEquals(ingredients, LegacySectionDetector.ingredients(ingredients))
    }

    @Test
    fun `existing headers are kept`() {
        val text = "# Dough\n1 cup flour"
        assertEquals(text, LegacySectionDetector.ingredients(text))
    }
}
